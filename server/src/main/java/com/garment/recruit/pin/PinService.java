package com.garment.recruit.pin;

import com.garment.recruit.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class PinService {
    private final JdbcTemplate jdbc;
    private final PaymentGateway paymentGateway;

    public PinService(JdbcTemplate jdbc, PaymentGateway paymentGateway) { this.jdbc = jdbc; this.paymentGateway = paymentGateway; }

    public PinConfig config() {
        return new PinConfig(number("pinPriceFen", 1000), number("pinDayHours", 24), number("pinIntervalMinutes", 10));
    }

    @Transactional
    public OrderResult createOrder(CreateOrder request) {
        long userId = request.userId() == null ? 1L : request.userId();
        int days = Math.max(1, Math.min(365, request.days()));
        long price = config().priceFen();
        long postId = request.postId();
        Long existing = jdbc.query("SELECT id FROM payment_orders WHERE idempotency_key=?", rs -> rs.next() ? rs.getLong(1) : null, request.idempotencyKey());
        if (existing != null) return order(existing);
        Long owner = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        boolean testSuccess = "TEST_SUCCESS".equalsIgnoreCase(request.paymentMode()) && paymentGateway instanceof TestPaymentGateway;
        String status = testSuccess ? "PAID" : "PENDING";
        if (owner == null || owner != userId) throw new IllegalArgumentException("只能为本人发布的信息购买置顶");
        String orderNo = "PIN" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8);
        var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO payment_orders(order_no,user_id,post_id,days,amount_fen,status,payment_mode,idempotency_key,created_at,paid_at) VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo); ps.setLong(2, userId); ps.setLong(3, postId); ps.setInt(4, days); ps.setLong(5, price * days); ps.setString(6, status); ps.setString(7, request.paymentMode() == null ? "WECHAT" : request.paymentMode()); ps.setString(8, request.idempotencyKey()); if ("PAID".equals(status)) ps.setTimestamp(9, java.sql.Timestamp.from(Instant.now())); else ps.setTimestamp(9, null); return ps;
        }, keyHolder);
        long orderId = keyHolder.getKey().longValue();
        paymentGateway.createOrder(orderNo, price * days);
        if ("PAID".equals(status)) grantPaidPin(orderId, userId, postId, days);
        return new OrderResult(String.valueOf(orderId), orderNo, days, price * days, status);
    }

    @Transactional
    public OrderResult notifyPayment(PaymentNotify request) {
        Long orderId = jdbc.queryForObject("SELECT id FROM payment_orders WHERE order_no=?", Long.class, request.orderNo());
        if (orderId == null) throw new IllegalArgumentException("订单不存在");
        OrderResult order = order(orderId);
        if ("PAID".equals(order.status())) return order;
        Integer notificationExists = jdbc.queryForObject("SELECT COUNT(*) FROM payment_notifications WHERE notification_id=?", Integer.class, request.notificationId());
        if (notificationExists != null && notificationExists > 0) return order(orderId);
        jdbc.update("INSERT INTO payment_notifications(order_no,notification_id,success,received_at) VALUES (?,?,?,CURRENT_TIMESTAMP)", request.orderNo(), request.notificationId(), request.success());
        if (request.success()) {
            jdbc.update("UPDATE payment_orders SET status='PAID',paid_at=CURRENT_TIMESTAMP WHERE id=? AND status='PENDING'", orderId);
            grantPaidPin(orderId, Long.parseLong(jdbc.queryForObject("SELECT user_id FROM payment_orders WHERE id=?", String.class, orderId)), Long.parseLong(jdbc.queryForObject("SELECT post_id FROM payment_orders WHERE id=?", String.class, orderId)), jdbc.queryForObject("SELECT days FROM payment_orders WHERE id=?", Integer.class, orderId));
        } else jdbc.update("UPDATE payment_orders SET status='FAILED' WHERE id=? AND status='PENDING'", orderId);
        return order(orderId);
    }

    @Transactional
    public long freePin(long postId, int days, long adminId) {
        String status = jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId);
        if (!"PUBLISHED".equals(status)) throw new IllegalArgumentException("只有已公开信息可以置顶");
        return grant("FREE", null, adminId, postId, days);
    }

    @Transactional
    public void revoke(long entitlementId, String reason) {
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE id=? AND pin_type='FREE'", reason, entitlementId);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)", 1, "PIN_FREE_REVOKE", "PIN", entitlementId, reason == null ? "" : reason);
    }

    @Transactional
    public int refreshDue() {
        var due = jdbc.query("SELECT id,post_id FROM pin_entitlements WHERE status='ACTIVE' AND cancelled_at IS NULL AND start_at<=CURRENT_TIMESTAMP AND end_at>CURRENT_TIMESTAMP AND refresh_at<=CURRENT_TIMESTAMP ORDER BY refresh_at,id LIMIT 1", (rs, n) -> new long[]{rs.getLong(1), rs.getLong(2)});
        if (due.isEmpty()) return 0;
        long entitlementId = due.get(0)[0], postId = due.get(0)[1];
        jdbc.update("UPDATE pin_entitlements SET refresh_at=CURRENT_TIMESTAMP WHERE id=?", entitlementId);
        jdbc.update("UPDATE posts SET published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP WHERE id=? AND status='PUBLISHED'", postId);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (1,'PIN_AUTO_REFRESH','POST',?,'{}',CURRENT_TIMESTAMP)", postId);
        return 1;
    }

    private void grantPaidPin(long orderId, long userId, long postId, int days) { grant("PAID", orderId, null, postId, days); }
    private long grant(String type, Long orderId, Long adminId, long postId, int days) {
        String duplicate = orderId == null ? "SELECT COUNT(*) FROM pin_entitlements WHERE post_id=? AND pin_type=? AND status='ACTIVE' AND end_at>CURRENT_TIMESTAMP" : "SELECT COUNT(*) FROM pin_entitlements WHERE order_id=? AND status='ACTIVE'";
        int exists = orderId == null ? jdbc.queryForObject(duplicate, Integer.class, postId, type) : jdbc.queryForObject(duplicate, Integer.class, orderId);
        if (exists > 0) return 0;
        Long userId = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        Instant start = Instant.now();
        Instant end = start.plus((long) days * config().dayHours(), ChronoUnit.HOURS);
        var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO pin_entitlements(post_id,user_id,pin_type,status,start_at,end_at,refresh_at,order_id,admin_id) VALUES (?,?,?,'ACTIVE',?,?,?, ?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, postId); ps.setLong(2, userId); ps.setString(3, type); ps.setTimestamp(4, java.sql.Timestamp.from(start)); ps.setTimestamp(5, java.sql.Timestamp.from(end)); ps.setTimestamp(6, java.sql.Timestamp.from(start)); if (orderId == null) ps.setObject(7, null); else ps.setLong(7, orderId); if (adminId == null) ps.setObject(8, null); else ps.setLong(8, adminId); return ps;
        }, keyHolder);
        Long id = keyHolder.getKey().longValue();
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)", adminId == null ? 1 : adminId, type.equals("FREE") ? "PIN_FREE_GRANT" : "PIN_PAID_GRANT", "POST", postId, "days=" + days);
        return id == null ? 0 : id;
    }

    private OrderResult order(long id) { return jdbc.queryForObject("SELECT id,order_no,days,amount_fen,status FROM payment_orders WHERE id=?", (rs, n) -> new OrderResult(String.valueOf(rs.getLong(1)), rs.getString(2), rs.getInt(3), rs.getLong(4), rs.getString(5)), id); }
    private long number(String key, long fallback) { try { return Long.parseLong(jdbc.queryForObject("SELECT config_value FROM system_configs WHERE config_key=?", String.class, key)); } catch (Exception ignored) { return fallback; } }

    public record PinConfig(long priceFen, long dayHours, long intervalMinutes) {}
    public record CreateOrder(Long userId, long postId, int days, String idempotencyKey, String paymentMode) {}
    public record PaymentNotify(String orderNo, String notificationId, boolean success) {}
    public record OrderResult(String orderId, String orderNo, int days, long amountFen, String status) {}
}
