# 数据模型（客户确认版 v1.0）

> 关联文档：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`REVIEW_RULES.md`](REVIEW_RULES.md)、[`CERTIFICATION.md`](CERTIFICATION.md)
>
> 说明：本文是目标模型，不改变现有代码；现有工程已具备 `users / categories / sites / posts / post_revisions / pin_entitlements / payment_orders / favorites / reports / system_configs / audit_logs`，本文在其上补充认证、审核、申诉、有效期和视频等字段。

## 1. 总览

```text
users ──< posts ──< post_revisions
  │        │
  │        ├──< pin_entitlements ──< payment_orders
  │        ├──< favorites
  │        ├──< reports
  │        ├──< post_reviews
  │        └──< post_appeals
  │
  ├──< user_certifications
  └──< user_messages

categories ──< posts
sites (level 1/2/3) ──< posts
admin_users ──< post_reviews / audit_logs
system_configs（价格、有效期、客服海报等）
```

## 2. 用户与认证

### 2.1 `users`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `openid` | VARCHAR(128) UNIQUE | 微信 openid |
| `unionid` | VARCHAR(128) NULL | 微信 unionid |
| `nickname` | VARCHAR(80) | 昵称 |
| `avatar_url` | VARCHAR(500) | 头像 |
| `phone` | VARCHAR(32) | 绑定手机号，登录后可见联系方式 |
| `status` | VARCHAR(24) | ACTIVE / BANNED |
| `created_at` | DATETIME(3) | 创建时间 |
| `updated_at` | DATETIME(3) | 更新时间 |

### 2.2 `user_certifications`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `user_id` | BIGINT FK | 用户 |
| `type` | VARCHAR(24) | REAL_NAME / ENTERPRISE / FACTORY |
| `status` | VARCHAR(24) | PENDING / APPROVED / REJECTED / EXPIRED / REVOKED |
| `real_name_encrypted` | VARCHAR(255) | 实名姓名（加密） |
| `id_no_encrypted` | VARCHAR(255) | 身份证号（加密） |
| `id_front_url` | VARCHAR(500) | 身份证正面 |
| `id_back_url` | VARCHAR(500) | 身份证反面 |
| `company_name` | VARCHAR(120) | 企业名称 |
| `credit_code_encrypted` | VARCHAR(255) | 统一社会信用代码（加密） |
| `license_url` | VARCHAR(500) | 营业执照 |
| `legal_person` | VARCHAR(80) | 法人/联系人 |
| `factory_name` | VARCHAR(120) | 工厂名称 |
| `factory_address` | VARCHAR(200) | 工厂地址 |
| `factory_photos_json` | JSON | 车间/设备照片 |
| `contact_phone` | VARCHAR(32) | 认证联系电话 |
| `field_visit` | BOOLEAN | 是否实地验厂 |
| `reviewed_by` | BIGINT | 审核管理员 |
| `reviewed_at` | DATETIME(3) | 审核时间 |
| `reject_code` | VARCHAR(16) | C01–C08 |
| `reject_note` | VARCHAR(300) | 驳回说明 |
| `expire_at` | DATETIME(3) | 认证有效期 |
| `revoked_at` | DATETIME(3) | 撤销时间 |
| `revoke_reason` | VARCHAR(300) | 撤销原因 |
| `created_at` | DATETIME(3) | 提交时间 |

索引：`(user_id, type, status)`、`(status, expire_at)`。同一用户同一类型只保留一条有效/待审记录。

## 3. 分类与站点

### 3.1 `categories`

现有六类，`sort_order` 调整为：

| code | name | sort_order |
|---|---|---|
| RECRUIT | 招工 | 10 |
| OUTSOURCE | 裁片外发 | 20 |
| SOURCE | 寻找货源 | 30 |
| RENT_TRANSFER | 出租/转让 | 40 |
| RESUME | 简历库 | 50 |
| PROMOTION | 商业推广 | 60 |

### 3.2 `sites`

沿用现有三级：

- `level=1`：城市/省份分组（广州市、佛山市、东莞市、中山市、湖北省、测试站点），选择器只作分组标题，不可选。
- `level=2`：区/镇（海珠区、番禺区、新塘镇等），用户可选。
- `level=3`：镇/村/片区（南村、大石、石基、南浦、新桥、化龙等），首页标签筛选。

字段：`id, parent_id, level, name, official_name, site_code, geo_type, aliases, sort_order, enabled, is_featured`。

规则：

- `posts.site_id` 指向 `level=2`（区/镇）。
- `posts.sub_site_id` 指向 `level=3`（镇/村/片区），可为空。
- 测试站点 `enabled=FALSE`，生产接口默认隐藏。
- 若现有数据 `posts.site_id` 指向三级站点，迁移时回填 `site_id=父级`、`sub_site_id=原站点`。

## 4. 信息

### 4.1 `posts`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `user_id` | BIGINT FK | 发布人 |
| `category_id` | BIGINT FK | 分类 |
| `site_id` | BIGINT FK | 区/镇 |
| `sub_site_id` | BIGINT NULL | 镇/村/片区 |
| `title` | VARCHAR(60) | 标题 |
| `content` | TEXT | 正文（纯文本或富文本 HTML） |
| `content_format` | VARCHAR(16) | PLAIN / RICH |
| `extra_data` | JSON | 分类专属字段 |
| `contact_name` | VARCHAR(30) | 联系人 |
| `contact_phone` | VARCHAR(32) | 联系电话 |
| `contact_wechat` | VARCHAR(80) | 微信号（选填） |
| `address_text` | VARCHAR(150) | 详细地址 |
| `images_json` | JSON | 最多 6 张图 |
| `video_url` | VARCHAR(500) | 最多 1 个视频 |
| `status` | VARCHAR(24) | 见枚举 |
| `review_reason_code` | VARCHAR(16) | R01–R10 |
| `review_reason_note` | VARCHAR(300) | 驳回备注 |
| `is_pinned` | BOOLEAN | 冗余标记，便于 feed 排序 |
| `published_at` | DATETIME(3) | 最新展示时间（排序用） |
| `refresh_at` | DATETIME(3) | 最近刷新时间（自动刷新） |
| `expire_at` | DATETIME(3) | 信息有效期 |
| `view_count` | INT | 浏览数 |
| `created_at` | DATETIME(3) | 原始创建时间（仅内部） |
| `updated_at` | DATETIME(3) | 更新时间 |

### 4.2 `post_revisions`

保留现有审核版本表，补充：

- `content_format`
- `images_json`
- `video_url`
- `extra_data`
- `review_status`（PENDING / APPROVED / REJECTED）
- `review_reason`（代码 + 备注）
- `reviewed_by`、`reviewed_at`

发布/编辑时写入新版本；审核通过后切换 `published_revision_id`；历史版本用于审计和申诉。

### 4.3 `post_reviews`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `post_id` | BIGINT FK | 信息 |
| `revision_id` | BIGINT NULL | 审核版本 |
| `admin_id` | BIGINT FK | 审核人 |
| `action` | VARCHAR(24) | APPROVE / REJECT / OFFLINE / RESTORE |
| `reason_code` | VARCHAR(16) | R01–R10 |
| `note` | VARCHAR(300) | 备注 |
| `before_status` | VARCHAR(24) | 变更前 |
| `after_status` | VARCHAR(24) | 变更后 |
| `created_at` | DATETIME(3) | 时间 |

### 4.4 `post_appeals`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `post_id` | BIGINT FK | 信息 |
| `user_id` | BIGINT FK | 申诉人 |
| `reason` | VARCHAR(1000) | 申诉理由 |
| `evidence_json` | JSON | 最多 3 张凭证 |
| `status` | VARCHAR(24) | PENDING / APPROVED / REJECTED |
| `admin_id` | BIGINT NULL | 处理人 |
| `result` | VARCHAR(300) | 处理结果 |
| `created_at` | DATETIME(3) | 提交时间 |
| `handled_at` | DATETIME(3) | 处理时间 |

约束：同一 `post_id` 只能有一条 `PENDING` 申诉；每篇最多 1 次申诉。

## 5. 互动与举报

### 5.1 `favorites`

现有表保留：`user_id + post_id` 唯一。

### 5.2 `reports`

现有表补充：

- `handled_by` BIGINT NULL
- `result` VARCHAR(300)
- `handled_at` DATETIME(3)（已有）
- `status`：PENDING / HANDLED / REJECTED

## 6. 置顶与订单

### 6.1 `pin_entitlements`

现有表保留：

- `post_id, user_id, pin_type(FREE/PAID), status, start_at, end_at, refresh_at, order_id, admin_id, cancelled_at, cancel_reason`
- 索引：`(status, end_at, refresh_at)`、`(post_id, status)`

规则：

- `end_at` 是置顶到期时间；续费从 `MAX(now, end_at)` 顺延。
- `refresh_at` 是最近一次自动/手动刷新时间。
- 同一信息同一时间只能有一条有效权益。

### 6.2 `payment_orders`

现有表保留，补充：

- `payment_method`：WECHAT / WALLET
- `refunded_at` DATETIME NULL
- `refund_reason` VARCHAR(300)
- `paid_at`（已有）
- `days`、`amount_fen`、`idempotency_key` 唯一
- 订单状态：CREATED / PAYING / PAID / FAILED / REFUNDED / CLOSED

### 6.3 钱包（保留，非主支付）

- `wallet_accounts`：用户余额
- `wallet_orders`：充值订单
- `wallet_ledger`：收支流水

规则：下单默认微信支付；余额足够时可选金币抵扣；不强制充值。

## 7. 管理

### 7.1 `admin_users`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `username` | VARCHAR(64) UNIQUE | 登录名 |
| `password_hash` | VARCHAR(255) | 密码哈希 |
| `role` | VARCHAR(16) | SUPER / OPS |
| `status` | VARCHAR(24) | ACTIVE / DISABLED |
| `last_login_at` | DATETIME(3) | 最近登录 |
| `created_at` | DATETIME(3) | 创建时间 |

- SUPER：老板，全部权限。
- OPS：运营管理员，审核/抽查/认证/举报/信息/用户/订单查看；无价格、配置、管理员、退款终审权限。
- 登录建议：密码 + 短信/2FA；失败锁定；操作留痕。

### 7.2 `user_messages`

用于审核结果、申诉结果、认证结果、置顶到期等站内提示；不做订阅消息。

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK | 自增 |
| `user_id` | BIGINT FK | 用户 |
| `type` | VARCHAR(32) | REVIEW / APPEAL / CERT / PIN / SYSTEM |
| `title` | VARCHAR(100) | 标题 |
| `content` | VARCHAR(500) | 内容 |
| `related_type` | VARCHAR(32) | POST / ORDER / CERT |
| `related_id` | BIGINT | 关联 ID |
| `read_at` | DATETIME(3) | 已读时间 |
| `created_at` | DATETIME(3) | 时间 |

### 7.3 `system_configs`

在现有键上补充：

| key | 示例值 | 说明 |
|---|---|---|
| `pinPriceFen` | `1000` | 置顶单价（分/天） |
| `pinMaxDays` | `30` | 单次最多天数（滑动条上限） |
| `pinMaxTotalDays` | `60` | 剩余置顶总时长上限 |
| `pinDayHours` | `24` | 一天小时数 |
| `pinIntervalMinutes` | `10` | 自动刷新间隔 |
| `postTtlDays` | `30` | 信息有效期 |
| `reviewSlaMinutes` | `30` | 普通审核时效 |
| `reviewPriorityMinutes` | `15` | 付费置顶优先时效 |
| `freeRefreshPerDay` | `0` | 免费刷新次数（不做） |
| `supportShareTip` | `true` | 置顶页自行分享提示 |
| `serviceWechatId` | `fuzhuangxinxi` | 客服微信号（可选） |
| `serviceWechatPoster` | URL | 客服海报图 |
| `serviceWechatQrPath` | URL | 兼容旧二维码字段 |
| `reviewMode` | `MACHINE_MANUAL_SPOT` | 机器+人工+抽查 |
| `paymentMode` | `WECHAT` | 主支付 |

### 7.4 `audit_logs`

现有表保留：`actor_id, action, target_type, target_id, detail JSON, created_at`。补充 `actor_role`、`ip`、`user_agent`（如可得）。

## 8. 枚举

| 枚举 | 值 |
|---|---|
| 信息状态 | DRAFT / PENDING / PUBLISHED / REJECTED / OFFLINE / EXPIRED |
| 审核动作 | APPROVE / REJECT / OFFLINE / RESTORE |
| 认证类型 | REAL_NAME / ENTERPRISE / FACTORY |
| 认证状态 | PENDING / APPROVED / REJECTED / EXPIRED / REVOKED |
| 置顶类型 | FREE / PAID |
| 置顶状态 | ACTIVE / EXPIRED / CANCELLED |
| 订单状态 | CREATED / PAYING / PAID / FAILED / REFUNDED / CLOSED |
| 支付方式 | WECHAT / WALLET |
| 举报状态 | PENDING / HANDLED / REJECTED |
| 申诉状态 | PENDING / APPROVED / REJECTED |
| 内容格式 | PLAIN / RICH |

## 9. 时间与排序规则

| 字段 | 用途 |
|---|---|
| `created_at` | 原始创建，仅内部审计，不展示 |
| `published_at` | 用户看到的“最新发布时间”，列表/详情展示、普通排序 |
| `refresh_at` | 自动刷新/置顶刷新时间，置顶组排序 |
| `expire_at` | 信息有效期，到期下架 |
| `pin_entitlements.end_at` | 置顶到期时间 |

规则：

- 首次审核通过：`published_at = 审核通过时间`。
- 购买置顶：`published_at = 支付成功时间`；`end_at = max(now, 当前 end_at) + days`；`expire_at = max(expire_at, end_at)`。
- 自动刷新：更新 `published_at`、`refresh_at`；不延长 `expire_at`（置顶购买时已保证覆盖）。
- 普通刷新：不做免费刷新；如后续开启，只更新 `published_at`，不延长 `expire_at`。
- 编辑：不更新 `published_at`；审核期间隐藏；置顶暂停，通过后恢复。
- 列表排序：

```sql
ORDER BY
  EXISTS (有效置顶权益) DESC,
  COALESCE(refresh_at, published_at) DESC,
  id DESC
```

- 普通信息按 `published_at DESC`；置顶组按 `refresh_at DESC`。
- 展示时间：`created_at` 永不展示；只展示 `published_at` 的相对时间。

## 10. 索引建议

- `posts(status, site_id, sub_site_id, category_id, published_at, id)`
- `posts(status, site_id, category_id, is_pinned, published_at, id)`
- `pin_entitlements(status, end_at, refresh_at)`
- `payment_orders(status, created_at)`、`order_no` 唯一、`idempotency_key` 唯一
- `reports(status, created_at)`
- `post_reviews(post_id, created_at)`
- `post_appeals(status, created_at)`
- `user_certifications(user_id, type, status)`、`(status, expire_at)`
- `user_messages(user_id, read_at, created_at)`
- `audit_logs(target_type, target_id, created_at)`

## 11. 迁移与兼容

1. 分类排序：`OUTSOURCE` 20、`SOURCE` 30、`RENT_TRANSFER` 40，其余不变。
2. 测试站点 `enabled=FALSE`；生产接口过滤。
3. `posts` 增加 `sub_site_id`，按现有 `site_id` 的父级回填；现有三级 `site_id` 迁移为 `sub_site_id` + 父级 `site_id`。
4. `posts` 增加 `expire_at`，存量数据回填 `published_at + 30 天`；已过期的置为 `EXPIRED`。
5. `posts` 增加 `images_json`、`video_url`、`content_format`，从最新 `post_revisions` 回填。
6. `posts` 增加 `review_reason_code/note`，从最新驳回记录回填。
7. 新增 `user_certifications`、`post_reviews`、`post_appeals`、`admin_users`、`user_messages`。
8. `system_configs` 增加置顶上限、有效期、客服海报、审核模式等键。
9. 生产库不写入测试用户、测试信息、模拟订单；测试数据只进隔离开发库。
10. 迁移脚本需可重复执行；重要变更先备份。

## 12. 隐私与安全

- 手机号、身份证号、营业执照号、证件照片：加密存储；后台脱敏展示；查看留痕。
- 联系方式：未登录脱敏；登录后完整；接口限流，禁止批量导出。
- 认证资料：仅管理员可见；用户注销时按隐私政策删除/匿名化。
- 支付：金额后端计算；回调验签、解密、金额校验、幂等。
- 审计日志不可删除，至少保留 2 年。
- 图片/视频上传：类型、大小、时长校验；内容安全检测；OSS 私有读 + 签名 URL。
