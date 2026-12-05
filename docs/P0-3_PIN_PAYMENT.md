# P0-3 置顶购买与支付记录

> 状态：页面、订单、时间规则、TEST 支付完成；真实微信支付 v3 待商户参数。
>
> 关联：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`DATA_MODEL.md`](DATA_MODEL.md)、[`P0-2_REVIEW_ADMIN.md`](P0-2_REVIEW_ADMIN.md)

## 1. 目标

- 置顶购买页：滑动选择 1–30 天，10 元/天，实时总价与预计到期时间。
- 置顶/刷新后更新最新展示时间，不保留原始发布时间。
- 订单、续费、剩余天数、置顶状态可查。
- 先用 TEST 适配器走通支付闭环；真实微信支付参数到位后切换。
- 购买页提示“自行分享朋友圈/微信群”，平台不代发。

## 2. 后端

### 2.1 接口

| 接口 | 作用 |
|---|---|
| `GET /api/v1/pin/config` | 单价、最大天数、最大总时长、分享提示 |
| `GET /api/v1/posts/{postId}/pin` | 本人信息置顶状态/剩余天数/到期时间 |
| `GET /api/v1/orders/pin` | 本人置顶订单 |
| `POST /api/v1/orders/pin` | 创建置顶订单 `{postId,days,idempotencyKey,paymentMode}` |
| `POST /api/v1/payment/notify` | 支付回调（正式微信支付待接入） |

### 2.2 规则

- 单价 `1000` 分/天（10 元），配置键 `pinPriceFen`。
- 单次 1–30 天，最大 30 天；后台配置 `pinMaxDays` 可调。
- 同一信息剩余置顶总时长不超过 60 天（`pinMaxTotalDays`）。
- 只能为本人、已公开信息购买。
- 续费从当前有效置顶到期时间顺延，新订单 `end_at = max(now, 当前到期) + days`。
- 支付成功后：
  - 写 `pin_entitlements`，`status=ACTIVE`；
  - 更新 `posts.published_at=CURRENT_TIMESTAMP`、`refresh_at=CURRENT_TIMESTAMP`；
  - 用户端只展示最新时间，不展示 `created_at`。
- 自动刷新仍按 `pinIntervalMinutes` 轮换，更新 `published_at/refresh_at`。
- 到期后 `is_pinned` 失效，恢复普通排序。
- 订单幂等：同一 `idempotencyKey` 返回同一订单。
- TEST 适配器仅 dev/docker-dev；生产 `WechatPaymentGateway` 缺少商户参数时拒绝模拟支付。

### 2.3 订单字段

`payment_orders` + `pin_entitlements`：

- 订单号、用户、信息、天数、金额、状态、支付方式、幂等键、创建/支付时间。
- 权益开始/到期时间、刷新时间。
- 订单列表联表返回信息标题、置顶到期时间。

## 3. 前端

### 3.1 置顶购买页 `pages/pin-purchase/index`

- 展示信息标题、分类/站点、当前置顶状态/剩余天数/到期时间。
- 滑动条：1–30 天，步长 1；快捷 1/7/15/30 天。
- 实时显示单价、合计、预计置顶到期时间。
- 当前已置顶时显示“当前已置顶，剩余 X 天，到期 …”。
- 提示：置顶曝光；朋友圈/微信群需自行分享。
- 支付按钮：TEST 环境直接成功；正式环境创建待支付订单并提示。
- 成功页：订单号、天数、金额、“查看信息并分享”“完成”。

### 3.2 我的订单 `pages/orders/index`

- 订单号、信息标题、天数、金额、状态、创建/支付时间、置顶到期。
- 查看信息、续费。

### 3.3 入口

- 信息详情页：本人信息显示“置顶刷新”。
- 首页信息卡片：本人信息显示“置顶”。
- 个人中心 → 我的订单。

### 3.4 分享

- 详情页增加 `open-type="share"` 分享按钮，支持 `onShareAppMessage` / `onShareTimeline`。
- 置顶成功页提示自行分享，平台不代发。

## 4. 支付说明

- 当前 `API_ENV=local` 使用 `TEST_SUCCESS`，后端 `TestPaymentGateway` 直接标记支付成功并开通权益。
- `API_ENV=production` 使用 `WECHAT`，后端创建 PENDING 订单；真实 `wx.requestPayment`、商户签名、回调验签、解密、金额校验尚未接入。
- 需要的商户参数：
  - 商户号 `WECHAT_MCH_ID`
  - API v3 密钥 `WECHAT_API_V3_KEY`
  - 商户证书/私钥
  - 小程序 AppID/Secret
  - 支付回调地址
- 未提供前，不能宣称正式支付完成，也不能在正式环境使用 TEST 适配器。

## 5. 验证

### 5.1 自动化

`mvn clean test`：

- PinFlowTest：4/4
- AdminFlowTest：6/6
- AuthFlowTest：8/8
- ContentSafetyServiceTest：4/4
- Fix01FoundationTest：7/7
- Fix01ProductionContractTest：3/3
- ProductionSecurityTest：1/1
- 合计 33 项通过，0 失败

覆盖：

- 配置返回 10 元/天、最多 30 天、总时长 60 天、分享提示。
- 购买 3 天：金额 3000 分、订单 PAID、权益 ACTIVE、`published_at` 更新。
- 公开详情 `isPinned=true`；置顶状态接口返回剩余天数和到期时间；订单列表返回标题与到期。
- 31 天/0 天被拒绝；非本人信息被拒绝。

### 5.2 MySQL/Docker

- 重建 `backend-dev`，MySQL dev 正常。
- 实测：创建并审核通过信息 → 购买 3 天置顶 TEST_SUCCESS → 订单 PAID、金额 3000 分 → 公开详情 `pinType=PAID`、`isPinned=true` → 置顶状态剩余 3 天 → 订单列表有标题/到期时间。
- 测试数据已清理。
- 修复 MySQL `audit_logs.detail` JSON 校验：所有置顶/审核审计改为合法 JSON。
- 修复 MySQL `CURRENT_TIMESTAMP` 秒精度导致新置顶 1 秒内不可见：`start_at` 前移 2 秒，实测购买后立即 `isPinned=true`。

### 5.3 前端

- 新增页面通过 TypeScript `tsc --noEmit` 临时检查。
- 新增/修改 WXML/WXSS 通过微信 `wcc`/`wcsc` 编译。
- 微信开发者工具视觉/点击验收待人工执行。

## 6. 未完成

- 真实微信支付 v3 下单、`wx.requestPayment`、回调验签、解密、金额校验、退款。
- 正式支付成功后订单状态同步与前端轮询/回调页。
- 首页橙色营销条尚未恢复，入口目前为本人卡片/详情页。
- 我的发布页面仍为占位；置顶入口通过本人信息卡片/详情页。
- 置顶页面视觉、滑块体验、键盘/真机待验收。
- 信息 30 天有效期与置顶有效期联动尚未实现（P0-4）。

## 7. 下一步（P0-4）

1. 发布图片最多 6 张、视频 1 个 ≤60 秒、富文本。
2. 图片/视频上传、OSS/COS、内容安全。
3. 信息 30 天有效期、到期下架、重新发布。
4. 置顶有效期与信息有效期联动。
5. 首页营销条、我的发布页收尾。

> **2026-12-05 更新**：客户确认首期不收费，`MONETIZATION_ENABLED=false`，前端隐藏置顶/充值/订单入口，后端拒绝置顶/充值下单。本文档记录的是支付能力实现，待后续恢复收费时使用。
