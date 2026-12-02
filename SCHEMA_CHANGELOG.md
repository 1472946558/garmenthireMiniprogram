# SCHEMA_CHANGELOG

## V2__feed_business

- 扩展 `posts`：`user_id`、`refresh_at`、`pending_revision_id`、`published_revision_id`，允许待审核信息没有 `published_at`。
- 新增 `users`、`post_revisions`、`pin_entitlements`、`payment_orders`、`payment_notifications`、`system_configs`、`audit_logs`。
- 增加站点/分类/状态/置顶有效期查询所需索引。
- H2 开发迁移包含公开信息流测试种子；MySQL 独立验收种子位于 `server/src/main/resources/db/seed/dev/`，不被正式配置自动加载。

## V3__favorite_report

- 新增 `favorites`，按 `(user_id,post_id)` 唯一约束，Feed 返回当前用户 `isFavorited`。
- 新增 `reports`，保存举报原因、说明、处理状态和 `client_request_id`，重复提交幂等。
