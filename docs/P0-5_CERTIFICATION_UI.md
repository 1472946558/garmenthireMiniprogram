# P0-5 认证、客服海报与 UI 收尾记录

> 状态：代码完成，MySQL/Docker 冒烟通过；认证材料私有存储、真实微信内容安全/支付、人工视觉验收待完成。
>
> 关联：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`CERTIFICATION.md`](CERTIFICATION.md)、[`P0-4_MEDIA_EXPIRY.md`](P0-4_MEDIA_EXPIRY.md)

## 1. 分类顺序

最终顺序已落库并同步前端：

```text
招工 → 裁片外发 → 寻找货源 → 出租/转让 → 简历库 → 商业推广
```

- `V8__category_order.sql` 重排 `categories.sort_order`。
- 首页第一排：搜索 + 招工 + 裁片外发。
- 首页第二排：寻找货源 + 出租/转让 + 简历库 + 商业推广。
- 发布页分类顺序同步。
- 后端测试更新为新顺序。

## 2. 区域选择器

- 区域选择按城市/省份分组，4 列展示区/镇。
- 选中项使用品牌浅色底 + 主色文字 + 定位图标。
- 点击站点即选中并关闭，刷新首页信息流，符合客户截图交互。
- 测试站点 `enabled=FALSE`，公开接口过滤，不在正式环境显示。
- 首页保留下级镇标签筛选（南村/大石/石基/南浦/新桥/化龙）。

## 3. 认证体系

### 3.1 数据库

`V9__certifications.sql`：

- `user_certifications`：实名/企业/工厂认证记录、状态、材料、审核人、有效期、驳回原因。
- `users.cert_badges`：已通过认证类型冗余字段，格式 `REAL_NAME,ENTERPRISE,FACTORY`。

### 3.2 用户端

页面：`pages/certification/index`

- 三种类型：实名认证、企业认证、工厂认证。
- 实名：姓名、身份证号、身份证正反面、联系电话。
- 企业：企业名称、统一社会信用代码、法人/联系人、营业执照、联系电话。
- 工厂：工厂名称、地址、工厂/车间照片（最多 6 张）、联系电话。
- 状态：审核中/已通过/已驳回/已过期/已撤销；显示驳回原因和有效期。
- 认证资料仅管理员可见证件字段，用户端只展示标签。

### 3.3 标签展示

- 信息卡片：标题下方显示 `工厂认证/企业认证/实名认证` 小标签。
- 详情页：标题下方展示全部有效标签。
- 颜色：
  - 工厂 `#0E9F6E`
  - 企业 `#1745ED`
  - 实名 `#5B6B8C`
- 认证通过/撤销时重算 `users.cert_badges`，信息流和详情立即变化。
- 认证有效期 1 年。

### 3.4 管理后台

- 新增“认证”tab + 待审核徽标。
- 展示类型、用户、企业/工厂名称、地址、信用代码、联系人、材料图片。
- 通过 / 驳回（驳回必须填写原因）。
- 认证动作写审计日志。
- 截图：

![后台认证审核](../evidence/P0-5/admin-certifications.png)

## 4. 客服海报

- 客户提供的客服海报已放入 `assets/service-wechat-poster.jpg`。
- `/api/v1/config/public` 返回 `serviceWechatPoster`，可用 `system_configs.serviceWechatPoster` 覆盖。
- 客服页展示海报，支持长按识别、保存到相册、复制客服微信号。
- 详情页“添加客服微信”弹窗同步使用海报。
- 不再做独立微信群列表；加群统一由客服引导。

## 5. 首页与其他 UI

- 首页新增橙色“置顶刷新 10 元/天”营销条，点击进入我的发布。
- 底部导航 4 个 tab：首页 / 发布信息 / 客服微信 / 我的。
- 我的发布、我的订单、认证中心入口已接通。
- 详情页支持图片、视频、富文本、认证标签、有效期、分享、置顶刷新。

## 6. 验证

### 6.1 自动化

`mvn -o clean test`：

- CertificationFlowTest：2/2
- MediaExpiryTest：3/3
- PinFlowTest：4/4
- AdminFlowTest：6/6
- AuthFlowTest：8/8
- ContentSafetyServiceTest：4/4
- Fix01FoundationTest：7/7
- Fix01ProductionContractTest：3/3
- ProductionSecurityTest：1/1
- 合计 38 项通过，0 失败

认证覆盖：

- 提交实名认证 → 管理后台待审。
- 审核通过 → `users.cert_badges=REAL_NAME`。
- 发布并审核信息 → 公开详情 `certBadges=REAL_NAME`。
- 企业认证驳回 → 我的认证返回 REJECTED 和驳回原因。

### 6.2 MySQL/Docker

- MySQL dev Flyway v7 → v8（分类顺序）→ v9（认证）。
- 分类接口返回最终顺序。
- `/config/public` 返回客服海报路径。
- 实名认证提交 → 后台通过 → `cert_badges=REAL_NAME` → 信息详情 `certBadges=REAL_NAME`。
- 管理后台认证 tab 用无头 Chrome 实际登录、打开、截图验证。
- 测试数据已清理。

### 6.3 前端

- TypeScript `tsc --noEmit` 通过。
- 认证/客服/首页/详情/发布/我的发布 WXML/WXSS 通过 `wcc`/`wcsc` 编译。
- 微信开发者工具视觉/点击验收待人工执行。

## 7. 未完成/风险

- **认证材料目前复用公开 `/uploads/**` 地址**，虽然 URL 为 UUID，但身份证/营业执照属于敏感信息。正式商用必须改为私有 OSS/COS + 管理后台签名 URL，或独立私有存储。
- 认证资料未加密存储（数据库字段明文），正式环境需加密/脱敏与访问审计。
- 真实微信内容安全接口、真实微信支付仍未接入。
- 管理后台视觉、认证表单、海报长按保存、区域点击切换需真机/开发者工具人工验收。
- 认证审核目前只有通过/驳回，缺少续期提醒、撤销入口、批量操作。
- 分类顺序变更会影响旧前端缓存；发布前需强制更新。

## 8. 下一步

1. 生产加固：认证材料私有存储/加密、OSS、内容安全、支付。
2. 真实微信登录/手机号、真实微信支付联调（等商户参数）。
3. 全链路真机验收、审核后台可用性、性能与监控。
4. 运营冷启动：种子信息、客服群、审核 SOP。
