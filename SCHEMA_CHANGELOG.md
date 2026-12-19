# SCHEMA_CHANGELOG

## FIX-01 production/V1__commercial_schema

- 正式配置改用 `classpath:db/migration/production`，不修改已执行的 V1–V3 历史迁移。
- 新增正式基线表及索引：`users`、`categories`、`sites`、`posts`、`post_revisions`、`pin_entitlements`、`payment_orders`、`payment_notifications`、`favorites`、`reports`、`system_configs`、`audit_logs`。
- 正式种子只写六大分类、6 个分组、29 个子站点和配置，不写测试用户、招聘信息、订单或模拟支付记录；测试站点保留但禁用。
- 所有业务表使用 `AUTO_INCREMENT`；Java 写入使用 `GeneratedKeyHolder`。正式环境不再用 `MAX(id)+1`。
- JSON 字段用于 `posts.extra_data`、`post_revisions.images_json`、`audit_logs.detail`；索引覆盖 Feed、审核、置顶、订单、举报和审计查询。

开发 H2 的 V4 仅做兼容性修复；开发种子仍只由 `dev` profile 使用，不能作为正式 MySQL 数据证据。

## V2__feed_business

- 扩展 `posts`：`user_id`、`refresh_at`、`pending_revision_id`、`published_revision_id`，允许待审核信息没有 `published_at`。
- 新增 `users`、`post_revisions`、`pin_entitlements`、`payment_orders`、`payment_notifications`、`system_configs`、`audit_logs`。
- 增加站点/分类/状态/置顶有效期查询所需索引。
- H2 开发迁移包含公开信息流测试种子；MySQL 独立验收种子位于 `server/src/main/resources/db/seed/dev/`，不被正式配置自动加载。

## V3__favorite_report

- 新增 `favorites`，按 `(user_id,post_id)` 唯一约束，Feed 返回当前用户 `isFavorited`。
- 新增 `reports`，保存举报原因、说明、处理状态和 `client_request_id`，重复提交幂等。
# FIX-01.3 开发环境数据隔离

## T01.6-A 业务筛选字典

新增 `category_filter_groups`、`category_filter_options`、`post_filter_relations`，用于把招工职位、外发品类和转让类型与分类信息建立真实数据库关联。迁移文件：`server/src/main/resources/db/migration/production/V2__business_filter_dictionary.sql`。

### T01.6-A 三级业务站点

新增迁移 `server/src/main/resources/db/migration/production/V3__business_site_metadata.sql`，为 `sites` 增加标准名称、业务编码、地理类型、别名、来源和优先展示字段，并初始化海珠、番禺、白云的客户指定三级业务区域。`posts.site_id` 继续复用统一信息主表，不新增按分类拆分的信息表。

## T02-A

无新增表。六类发布字段复用现有 `posts.extra_data` JSON 和 `post_revisions` 审核版本，避免重复建立分类展示表。

- 新增 Compose 服务 `mysql-dev`，数据库 `garment_recruit_dev`，宿主端口 3307，与生产数据库 3306 隔离。
- 新增 `scripts/seed-dev-mysql.sh`，仅允许写入数据库名包含 `_dev` 的开发库；每个公开有效站点生成30条 `开发测试-*` 信息。
- 正式库不写入本轮开发测试用户、招聘信息或模拟订单。

## Wallet recharge

- Added production migration `V4__wallet_recharge.sql` and H2 `V5__wallet_recharge.sql`.
- Added `wallets`, `wallet_recharge_orders`, `wallet_transactions`, and `wallet_payment_notifications`.
- Recharge success is idempotent by order status and notification ID.

## V20/V21 客户第二轮需求（2026-12-19）

- 生产与 H2 同步新增 `V20__resume_and_promotion_fields.sql`：
  - 简历库字段改名/排序，新增 `nativePlace`（籍贯）、`expectedSalary`（期望薪资）。
  - 商业推广停用 `merchantName`、`service`；裁片外发停用 `process`。
  - 清空简历历史详细地址。
- 生产与 H2 同步新增 `V21__recruit_permanent_posts.sql`：清空存量招工 `expire_at`，招工后续不再设置有效期。
- 业务代码新增 `PostValidityPolicy`，统一按分类计算有效期；生产已应用 V20/V21。
