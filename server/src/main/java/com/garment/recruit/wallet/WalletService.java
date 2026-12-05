package com.garment.recruit.wallet;

import com.garment.recruit.common.DbKeys;

import com.garment.recruit.pin.PaymentGateway;
import com.garment.recruit.pin.TestPaymentGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {
    private final JdbcTemplate jdbc;
    private final PaymentGateway paymentGateway;
    private final boolean monetizationEnabled;

    public WalletService(JdbcTemplate jdbc, PaymentGateway paymentGateway,
                         @Value("${app.monetization-enabled:false}") boolean monetizationEnabled) {
        this.jdbc = jdbc;
        this.paymentGateway = paymentGateway;
        this.monetizationEnabled = monetizationEnabled;
    }

    public List<PackageOption> packages() {
        return List.of(new PackageOption(20, 2000), new PackageOption(50, 5000), new PackageOption(100, 10000), new PackageOption(200, 20000));
    }

    @Transactional
    public Balance balance(long userId) {
        ensureWallet(userId);
        return jdbc.queryForObject("SELECT user_id,balance_coins FROM wallets WHERE user_id=?", (rs, n) -> new Balance(String.valueOf(rs.getLong(1)), rs.getLong(2)), userId);
    }

    @Transactional
    public RechargeOrder createOrder(CreateRechargeOrder request, long userId) {
        if (!monetizationEnabled) throw new IllegalArgumentException("当前为免费发布期，暂未开放在线支付");
        long coins = request.coins();
        if (coins <= 0 || coins > 10000) throw new IllegalArgumentException("充值金币数量不合法");
        if (request.idempotencyKey() == null || request.idempotencyKey().isBlank()) throw new IllegalArgumentException("缺少幂等键");
        Long existing = jdbc.query("SELECT id FROM wallet_recharge_orders WHERE idempotency_key=?", rs -> rs.next() ? rs.getLong(1) : null, request.idempotencyKey());
        if (existing != null) return order(existing);
        long amountFen = coins * 100L;
        boolean testSuccess = "TEST_SUCCESS".equalsIgnoreCase(request.paymentMode()) && paymentGateway instanceof TestPaymentGateway;
        // Every order is created as PENDING first. Only the payment gateway result
        // may transition it to PAID and create the wallet ledger entry.
        String status = "PENDING";
        String orderNo = "WALLET" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO wallet_recharge_orders(order_no,user_id,coins,amount_fen,status,payment_mode,idempotency_key,created_at,paid_at) VALUES (?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo); ps.setLong(2, userId); ps.setLong(3, coins); ps.setLong(4, amountFen); ps.setString(5, status); ps.setString(6, request.paymentMode() == null ? "WECHAT" : request.paymentMode()); ps.setString(7, request.idempotencyKey()); ps.setTimestamp(8, java.sql.Timestamp.from(Instant.now())); ps.setTimestamp(9, null); return ps;
        }, keyHolder);
        long orderId = DbKeys.requireId(keyHolder);
        paymentGateway.createOrder(orderNo, amountFen);
        if (testSuccess) applyRecharge(orderId);
        return order(orderId);
    }

    @Transactional
    public RechargeOrder notifyPayment(PaymentNotify request) {
        Long orderId = jdbc.query("SELECT id FROM wallet_recharge_orders WHERE order_no=?", rs -> rs.next() ? rs.getLong(1) : null, request.orderNo());
        if (orderId == null) throw new IllegalArgumentException("充值订单不存在");
        Integer duplicate = jdbc.queryForObject("SELECT COUNT(*) FROM wallet_payment_notifications WHERE notification_id=?", Integer.class, request.notificationId());
        if (duplicate != null && duplicate > 0) return order(orderId);
        jdbc.update("INSERT INTO wallet_payment_notifications(order_no,notification_id,success,received_at) VALUES (?,?,?,CURRENT_TIMESTAMP)", request.orderNo(), request.notificationId(), request.success());
        if (request.success()) applyRecharge(orderId); else jdbc.update("UPDATE wallet_recharge_orders SET status='FAILED' WHERE id=? AND status='PENDING'", orderId);
        return order(orderId);
    }

    public List<RechargeOrder> orders(long userId) {
        return jdbc.query("SELECT id,user_id,order_no,coins,amount_fen,status,payment_mode FROM wallet_recharge_orders WHERE user_id=? ORDER BY id DESC LIMIT 50", (rs, n) -> new RechargeOrder(String.valueOf(rs.getLong(2)), rs.getString(3), rs.getLong(4), rs.getLong(5), rs.getString(6), rs.getString(7), String.valueOf(rs.getLong(1))), userId);
    }

    private void applyRecharge(long orderId) {
        int changed = jdbc.update("UPDATE wallet_recharge_orders SET status='PAID',paid_at=CURRENT_TIMESTAMP WHERE id=? AND status<>'PAID'", orderId);
        if (changed == 0) return;
        RechargeOrder order = order(orderId);
        ensureWallet(Long.parseLong(order.userId()));
        jdbc.update("UPDATE wallets SET balance_coins=balance_coins+? WHERE user_id=?", order.coins(), order.userId());
        Balance after = balance(Long.parseLong(order.userId()));
        jdbc.update("INSERT INTO wallet_transactions(user_id,transaction_type,amount_coins,balance_after,order_no,remark) VALUES (?,?,?,?,?,?)", order.userId(), "RECHARGE", order.coins(), after.balanceCoins(), order.orderNo(), "金币充值");
    }

    private void ensureWallet(long userId) { jdbc.update("INSERT INTO wallets(user_id,balance_coins) SELECT ?,0 WHERE NOT EXISTS (SELECT 1 FROM wallets WHERE user_id=?)", userId, userId); }
    private RechargeOrder order(long id) { return jdbc.queryForObject("SELECT id,user_id,order_no,coins,amount_fen,status,payment_mode FROM wallet_recharge_orders WHERE id=?", (rs, n) -> new RechargeOrder(String.valueOf(rs.getLong(2)), rs.getString(3), rs.getLong(4), rs.getLong(5), rs.getString(6), rs.getString(7), String.valueOf(rs.getLong(1))), id); }

    public record PackageOption(long coins, long amountFen) {}
    public record Balance(String userId, long balanceCoins) {}
    public record CreateRechargeOrder(Long userId, long coins, String idempotencyKey, String paymentMode) {}
    public record PaymentNotify(String orderNo, String notificationId, boolean success) {}
    public record RechargeOrder(String userId, String orderNo, long coins, long amountFen, String status, String paymentMode, String orderId) {
        public RechargeOrder(String orderId, String orderNo, long coins, long amountFen, String status, String paymentMode) { this(null, orderNo, coins, amountFen, status, paymentMode, orderId); }
    }
}
