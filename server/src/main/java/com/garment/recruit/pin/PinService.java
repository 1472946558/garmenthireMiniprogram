package com.garment.recruit.pin;

import com.garment.recruit.common.DbKeys;
import com.garment.recruit.common.JsonDetails;
import com.garment.recruit.post.PostValidityPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class PinService {
    private final JdbcTemplate jdbc;
    private final PaymentGateway paymentGateway;
    private final boolean monetizationEnabled;

    public PinService(JdbcTemplate jdbc, PaymentGateway paymentGateway,
                      @Value("${app.monetization-enabled:false}") boolean monetizationEnabled) {
        this.jdbc = jdbc;
        this.paymentGateway = paymentGateway;
        this.monetizationEnabled = monetizationEnabled;
    }

    public PinConfig config() {
        return new PinConfig(
                monetizationEnabled ? number("pinPriceFen", 1000) : 0,
                number("pinDayHours", 24),
                number("pinIntervalMinutes", 10),
                number("pinMaxDays", 30),
                number("pinMaxTotalDays", 60),
                string("pinShareTip", "置顶后信息排在前面；建议自行分享到朋友圈/微信群。平台不代发朋友圈/群推广。")
        );
    }

    @Transactional
    public OrderResult createOrder(CreateOrder request, long userId) {
        if (!monetizationEnabled) throw new IllegalArgumentException("当前为免费发布期，暂未开放在线支付");
        PinConfig config = config();
        int days = request.days();
        if (days < 1 || days > config.maxDays()) {
            throw new IllegalArgumentException("置顶天数必须在 1–" + config.maxDays() + " 天之间");
        }
        long postId = request.postId();
        List<String> statuses = jdbc.query("SELECT status FROM posts WHERE id=?", (rs, rowNum) -> rs.getString(1), postId);
        if (statuses.isEmpty()) throw new IllegalArgumentException("信息不存在");
        if (!"PUBLISHED".equals(statuses.get(0))) throw new IllegalArgumentException("只有已公开的信息可以置顶");
        Long owner = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        if (owner == null || owner.longValue() != userId) throw new IllegalArgumentException("只能为本人发布的信息购买置顶");
        Long existing = jdbc.query("SELECT id FROM payment_orders WHERE idempotency_key=? AND user_id=?", rs -> rs.next() ? rs.getLong(1) : null, request.idempotencyKey(), userId);
        if (existing != null) return order(existing);
        long currentRemaining = remainingDays(postId);
        if (currentRemaining + days > config.maxTotalDays()) {
            throw new IllegalArgumentException("剩余置顶总时长不能超过 " + config.maxTotalDays() + " 天");
        }
        long price = config.priceFen();
        boolean testSuccess = "TEST_SUCCESS".equalsIgnoreCase(request.paymentMode()) && paymentGateway instanceof TestPaymentGateway;
        String status = testSuccess ? "PAID" : "PENDING";
        String orderNo = "PIN" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 8);
        var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO payment_orders(order_no,user_id,post_id,days,amount_fen,status,payment_mode,idempotency_key,created_at,paid_at) VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo); ps.setLong(2, userId); ps.setLong(3, postId); ps.setInt(4, days);
            ps.setLong(5, price * days); ps.setString(6, status); ps.setString(7, request.paymentMode() == null ? "WECHAT" : request.paymentMode());
            ps.setString(8, request.idempotencyKey());
            if ("PAID".equals(status)) ps.setTimestamp(9, Timestamp.from(Instant.now())); else ps.setTimestamp(9, null);
            return ps;
        }, keyHolder);
        long orderId = DbKeys.requireId(keyHolder);
        paymentGateway.createOrder(orderNo, price * days);
        if ("PAID".equals(status)) grantPaidPin(orderId, userId, postId, days);
        return new OrderResult(String.valueOf(orderId), orderNo, days, price * days, status);
    }

    @Transactional
    public OrderResult notifyPayment(PaymentNotify request) {
        Long orderId = jdbc.query("SELECT id FROM payment_orders WHERE order_no=?", rs -> rs.next() ? rs.getLong(1) : null, request.orderNo());
        if (orderId == null) throw new IllegalArgumentException("订单不存在");
        OrderResult order = order(orderId);
        if ("PAID".equals(order.status())) return order;
        Integer notificationExists = jdbc.queryForObject("SELECT COUNT(*) FROM payment_notifications WHERE notification_id=?", Integer.class, request.notificationId());
        if (notificationExists != null && notificationExists > 0) return order(orderId);
        jdbc.update("INSERT INTO payment_notifications(order_no,notification_id,success,received_at) VALUES (?,?,?,CURRENT_TIMESTAMP)", request.orderNo(), request.notificationId(), request.success());
        if (request.success()) {
            jdbc.update("UPDATE payment_orders SET status='PAID',paid_at=CURRENT_TIMESTAMP WHERE id=? AND status='PENDING'", orderId);
            grantPaidPin(orderId, Long.parseLong(jdbc.queryForObject("SELECT user_id FROM payment_orders WHERE id=?", String.class, orderId)),
                    Long.parseLong(jdbc.queryForObject("SELECT post_id FROM payment_orders WHERE id=?", String.class, orderId)),
                    jdbc.queryForObject("SELECT days FROM payment_orders WHERE id=?", Integer.class, orderId));
        } else {
            jdbc.update("UPDATE payment_orders SET status='FAILED' WHERE id=? AND status='PENDING'", orderId);
        }
        return order(orderId);
    }

    public PinStatus pinStatus(long postId, long userId) {
        Long owner = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        if (owner == null || owner.longValue() != userId) throw new IllegalArgumentException("只能查看本人信息的置顶状态");
        List<PinRow> rows = jdbc.query("""
                SELECT pin_type,end_at FROM pin_entitlements
                WHERE post_id=? AND status='ACTIVE' AND cancelled_at IS NULL
                  AND start_at<=CURRENT_TIMESTAMP AND end_at>CURRENT_TIMESTAMP
                ORDER BY end_at DESC LIMIT 1
                """, (rs, rowNum) -> new PinRow(rs.getString("pin_type"), rs.getTimestamp("end_at")), postId);
        PinConfig config = config();
        if (rows.isEmpty()) return new PinStatus(postId, false, "NONE", null, 0, config);
        PinRow row = rows.get(0);
        long remaining = Math.max(0, (Duration.between(Instant.now(), row.endAt().toInstant()).toHours() + 23) / 24);
        return new PinStatus(postId, true, row.type(), row.endAt().toInstant().toString(), remaining, config);
    }

    public List<OrderView> orders(long userId) {
        return jdbc.query("""
                SELECT o.id,o.order_no,o.post_id,o.days,o.amount_fen,o.status,o.payment_mode,o.created_at,o.paid_at,
                       p.title,pe.end_at
                FROM payment_orders o
                JOIN posts p ON p.id=o.post_id
                LEFT JOIN pin_entitlements pe ON pe.order_id=o.id
                WHERE o.user_id=?
                ORDER BY o.id DESC LIMIT 50
                """, (rs, rowNum) -> new OrderView(
                rs.getLong("id"), rs.getString("order_no"), rs.getLong("post_id"), rs.getString("title"),
                rs.getInt("days"), rs.getLong("amount_fen"), rs.getString("status"), rs.getString("payment_mode"),
                rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toInstant().toString(),
                rs.getTimestamp("paid_at") == null ? null : rs.getTimestamp("paid_at").toInstant().toString(),
                rs.getTimestamp("end_at") == null ? null : rs.getTimestamp("end_at").toInstant().toString()), userId);
    }

    @Transactional
    public long freePin(long postId, int days, long adminId) {
        if (days < 1 || days > config().maxDays()) throw new IllegalArgumentException("置顶天数不合法");
        String status = jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId);
        if (!"PUBLISHED".equals(status)) throw new IllegalArgumentException("只有已公开信息可以置顶");
        return grant("FREE", null, adminId, postId, days);
    }

    @Transactional
    public void cancelFree(long postId, long actorId, String reason) {
        List<Long> ids = jdbc.query("SELECT id FROM pin_entitlements WHERE post_id=? AND pin_type='FREE' AND status='ACTIVE' AND cancelled_at IS NULL",
                (rs, n) -> rs.getLong(1), postId);
        for (Long id : ids) {
            jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE id=?", reason, id);
        }
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?, 'PIN_CANCEL_BY_OWNER', 'POST', ?, ?, CURRENT_TIMESTAMP)",
                actorId, postId, JsonDetails.note(reason));
    }

    @Transactional
    public void refreshPost(long postId, long actorId) {
        String status = jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, postId);
        if (!"PUBLISHED".equals(status)) throw new IllegalArgumentException("只有已公开信息可以刷新");
        jdbc.update("UPDATE posts SET published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP WHERE id=? AND status='PUBLISHED'", postId);
        jdbc.update("UPDATE pin_entitlements SET refresh_at=CURRENT_TIMESTAMP WHERE post_id=? AND status='ACTIVE' AND cancelled_at IS NULL", postId);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?, 'POST_REFRESH_BY_OWNER', 'POST', ?, '{}', CURRENT_TIMESTAMP)", actorId, postId);
    }

    @Transactional
    public void revoke(long entitlementId, String reason) {
        jdbc.update("UPDATE pin_entitlements SET status='CANCELLED',cancelled_at=CURRENT_TIMESTAMP,cancel_reason=? WHERE id=? AND pin_type='FREE'", reason, entitlementId);
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)", 1, "PIN_FREE_REVOKE", "PIN", entitlementId, JsonDetails.note(reason));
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

    private void grantPaidPin(long orderId, long userId, long postId, int days) {
        grant("PAID", orderId, null, postId, days);
    }

    private long grant(String type, Long orderId, Long adminId, long postId, int days) {
        String duplicate = orderId == null
                ? "SELECT COUNT(*) FROM pin_entitlements WHERE post_id=? AND pin_type=? AND status='ACTIVE' AND end_at>CURRENT_TIMESTAMP"
                : "SELECT COUNT(*) FROM pin_entitlements WHERE order_id=? AND status='ACTIVE'";
        int exists = orderId == null
                ? jdbc.queryForObject(duplicate, Integer.class, postId, type)
                : jdbc.queryForObject(duplicate, Integer.class, orderId);
        if (exists > 0) return 0;
        Long userId = jdbc.queryForObject("SELECT user_id FROM posts WHERE id=?", Long.class, postId);
        Instant now = Instant.now();
        // MySQL CURRENT_TIMESTAMP has second precision; shift start slightly into the
        // past so the new entitlement is immediately visible to feed queries.
        Instant start = now.minusSeconds(2);
        Instant base = now;
        if ("PAID".equals(type)) {
            List<Timestamp> ends = jdbc.query("SELECT MAX(end_at) FROM pin_entitlements WHERE post_id=? AND pin_type='PAID' AND status='ACTIVE' AND end_at>CURRENT_TIMESTAMP",
                    (rs, rowNum) -> rs.getTimestamp(1), postId);
            if (!ends.isEmpty() && ends.get(0) != null && ends.get(0).toInstant().isAfter(base)) base = ends.get(0).toInstant();
        }
        Instant end = base.plus((long) days * config().dayHours(), ChronoUnit.HOURS);
        var keyHolder = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO pin_entitlements(post_id,user_id,pin_type,status,start_at,end_at,refresh_at,order_id,admin_id) VALUES (?,?,?,'ACTIVE',?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, postId); ps.setLong(2, userId); ps.setString(3, type);
            ps.setTimestamp(4, Timestamp.from(start)); ps.setTimestamp(5, Timestamp.from(end)); ps.setTimestamp(6, Timestamp.from(now));
            if (orderId == null) ps.setObject(7, null); else ps.setLong(7, orderId);
            if (adminId == null) ps.setObject(8, null); else ps.setLong(8, adminId);
            return ps;
        }, keyHolder);
        long id = DbKeys.requireId(keyHolder);
        String categoryCode = jdbc.queryForObject("SELECT c.code FROM posts p JOIN categories c ON c.id=p.category_id WHERE p.id=?", String.class, postId);
        if (PostValidityPolicy.isPermanent(categoryCode)) {
            // 招工没有有效期：置顶只刷新排序时间，不能重新写入有效期。
            jdbc.update("UPDATE posts SET published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP WHERE id=? AND status='PUBLISHED'", postId);
        } else {
            Timestamp currentExpire = jdbc.query("SELECT expire_at FROM posts WHERE id=?",
                    rs -> rs.next() ? rs.getTimestamp(1) : null, postId);
            Timestamp endTimestamp = Timestamp.from(end);
            Timestamp expireAt = currentExpire == null || currentExpire.before(endTimestamp) ? endTimestamp : currentExpire;
            jdbc.update("UPDATE posts SET published_at=CURRENT_TIMESTAMP,refresh_at=CURRENT_TIMESTAMP,expire_at=? WHERE id=? AND status='PUBLISHED'", expireAt, postId);
        }
        jdbc.update("INSERT INTO audit_logs(actor_id,action,target_type,target_id,detail,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)", adminId == null ? 1 : adminId, type.equals("FREE") ? "PIN_FREE_GRANT" : "PIN_PAID_GRANT", "POST", postId, JsonDetails.of("days", days));
        return id;
    }

    private long remainingDays(long postId) {
        List<Timestamp> ends = jdbc.query("SELECT MAX(end_at) FROM pin_entitlements WHERE post_id=? AND status='ACTIVE' AND end_at>CURRENT_TIMESTAMP",
                (rs, rowNum) -> rs.getTimestamp(1), postId);
        if (ends.isEmpty() || ends.get(0) == null) return 0;
        long hours = Math.max(0, Duration.between(Instant.now(), ends.get(0).toInstant()).toHours());
        return (hours + 23) / 24;
    }

    private OrderResult order(long id) {
        return jdbc.queryForObject("SELECT id,order_no,days,amount_fen,status FROM payment_orders WHERE id=?",
                (rs, n) -> new OrderResult(String.valueOf(rs.getLong(1)), rs.getString(2), rs.getInt(3), rs.getLong(4), rs.getString(5)), id);
    }

    private long number(String key, long fallback) {
        try { return Long.parseLong(jdbc.queryForObject("SELECT config_value FROM system_configs WHERE config_key=?", String.class, key)); }
        catch (Exception ignored) { return fallback; }
    }

    private String string(String key, String fallback) {
        try {
            String value = jdbc.queryForObject("SELECT config_value FROM system_configs WHERE config_key=?", String.class, key);
            return value == null || value.isBlank() ? fallback : value;
        } catch (Exception ignored) { return fallback; }
    }

    public record PinConfig(long priceFen, long dayHours, long intervalMinutes, long maxDays, long maxTotalDays, String shareTip) {}
    public record PinStatus(long postId, boolean pinned, String pinType, String endAt, long remainingDays, PinConfig config) {}
    public record CreateOrder(Long userId, long postId, int days, String idempotencyKey, String paymentMode) {}
    public record PaymentNotify(String orderNo, String notificationId, boolean success) {}
    public record OrderResult(String orderId, String orderNo, int days, long amountFen, String status) {}
    public record OrderView(long orderId, String orderNo, long postId, String title, int days, long amountFen,
                            String status, String paymentMode, String createdAt, String paidAt, String pinEndAt) {}
    private record PinRow(String type, Timestamp endAt) {}
}
