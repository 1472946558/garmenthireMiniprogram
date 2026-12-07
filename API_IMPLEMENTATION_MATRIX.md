# API_IMPLEMENTATION_MATRIX

## FIX-01 生产安全边界

生产 profile 使用 `ProductionSecurityConfig`：健康检查、公开站点/分类/公开配置可访问；后台审核、下架、免费置顶、支付通知等未认证请求默认拒绝。A01/P07 完成认证主体后再收窄到角色/用户归属授权。本轮没有把测试支付暴露到生产 profile。

| API | 实现 | 验证 |
|---|---|---|
| GET `/api/v1/posts` | 已实现，站点/分类/关键词/分页/hasMore/有效置顶排序 | HTTP PASS |
| GET `/api/v1/categories` | 已实现 | HTTP PASS |
| GET `/api/v1/sites` | 已实现 | HTTP PASS |
| GET `/api/v1/config/public` | 已实现，客服微信号后端配置 | HTTP PASS |
| POST `/api/v1/posts` | 已实现，保存 user/site/category，初始化 PENDING | HTTP PASS |
| POST `/api/v1/admin/posts/{id}/review` | 已实现，通过/驳回 | HTTP PASS |
| POST `/api/v1/admin/posts/{id}/offline` | 已实现，下架并取消有效置顶 | 代码覆盖 |
| GET `/api/v1/pin/config` | 已实现，1000 分/天 | HTTP PASS |
| POST `/api/v1/orders/pin` | 已实现，测试支付/金额计算/幂等 | HTTP PASS |
| POST `/api/v1/payment/notify` | 已实现，订单状态确认入口 | 代码覆盖 |
| POST `/api/v1/admin/pins/free` | 已实现 | 代码覆盖 |
| POST `/api/v1/admin/pins/{id}/revoke` | 已实现 | 代码覆盖 |
| POST `/api/v1/admin/pins/refresh` | 已实现，手动触发刷新 | 代码覆盖 |
| POST/DELETE `/api/v1/favorites` | 已实现，用户收藏切换及状态回传 | HTTP PASS |
| POST `/api/v1/reports` | 已实现，原因、说明、幂等请求号入库 | HTTP PASS |
| GET `/api/v1/posts/{id}` | 已实现，公开详情、分类专属字段、收藏及置顶状态 | HTTP PASS |
| GET `/api/v1/config/public` | 已返回客服微信号及客服二维码资源路径 | HTTP PASS |
# FIX-01.3 运行环境修复记录

## T01.6-A

| 接口 | 实现 | 数据源 |
|---|---|---|
| `GET /api/v1/filter-dictionaries` | 已实现，公开 GET | MySQL 字典表 |
| `GET /api/v1/posts` 的 `subSiteId/filterOptionId` | 已实现 | `posts` + `post_filter_relations` |
| `GET /api/v1/sites/{id}/children` | 已实现 | `sites.parent_id` |
| `GET /api/v1/categories/{id}/filters` | 已实现 | 分类筛选字典表 |

## T02-A 发布表单

| 能力 | 实现 | 持久化 |
|---|---|---|
| 六类动态表单 | 小程序 `pages/publish/index` | 统一 `POST /api/v1/posts` |
| 分类专属字段 | TypeScript 字段定义 | `posts.extra_data` JSON |
| 站点/三级站点 | `/sites`、`/sites/{id}/children` | `posts.site_id` 保存实际归属 |

| 项目 | 实际结果 |
|---|---|
| 本地 API | `http://127.0.0.1:18085/api/v1` |
| 分类 | HTTP 200，六大分类 |
| 站点 | HTTP 200，5组公开分组、28个有效站点 |
| Feed | HTTP 200，按 siteId 隔离 |
| 开发数据 | 每个公开站点30条，合计840条 |

| Wallet | `GET /wallet/packages`, `GET /wallet`, `GET /wallet/orders`, `POST /wallet/recharge-orders`, `POST /wallet/payment-notify` | Java `WalletService` + MySQL wallet tables | T02 payment foundation; real WeChat merchant signing pending |

## P0-1 登录与身份

| 接口 | 实现 | 验证 |
|---|---|---|
| `POST /api/v1/auth/login` | 微信 code2Session / dev 回退，签发 HMAC JWT | `AuthFlowTest` PASS |
| `POST /api/v1/auth/phone` | 微信手机号 code 换取号码；dev 回退测试号码 | `AuthFlowTest` PASS |
| `GET /api/v1/me` | 当前登录用户 | `AuthFlowTest` PASS |
| `POST /api/v1/posts` | 发布人只取 JWT，忽略客户端 userId | `AuthFlowTest` PASS |
| `POST / DELETE /api/v1/favorites` | 绑定登录用户 | `AuthFlowTest` PASS |
| `POST /api/v1/reports` | 绑定登录用户 | 代码覆盖 |
| `GET /api/v1/wallet`、`/wallet/orders`、`POST /wallet/recharge-orders` | 绑定登录用户 | `AuthFlowTest` PASS |
| `POST /api/v1/orders/pin` | 绑定登录用户并校验信息归属 | 代码覆盖 |
| 公开信息电话 | 未登录脱敏，登录后完整 | `AuthFlowTest` PASS |
| 生产安全 | 写接口需 JWT；管理接口需 ROLE_ADMIN（P0-2） | `ProductionSecurityTest` PASS |

真实验证仍待：微信 AppID/Secret 的 `wx.login` code2Session、真机手机号授权、开发者工具视觉验收。

## P0-2 审核与后台

| 接口 | 实现 | 验证 |
|---|---|---|
| `POST /api/v1/admin/auth/login` | 管理员账号密码登录，签发 ADMIN/OPS JWT | `AdminFlowTest` PASS |
| `GET /api/v1/admin/auth/me` | 当前管理员 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/reviews/pending` | 待审核分页列表 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/reviews/{id}` | 审核详情 + 审核历史 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/reviews/reasons` | R01–R10 理由 | 代码覆盖 |
| `POST /api/v1/admin/reviews/{id}/approve` | 通过并公开 | `AdminFlowTest` PASS |
| `POST /api/v1/admin/reviews/{id}/reject` | 驳回并记录理由 | `AdminFlowTest` PASS |
| `POST /api/v1/appeals` | 用户申诉 | `AdminFlowTest` PASS |
| `GET /api/v1/me/appeals` | 我的申诉 | 代码覆盖 |
| `GET /api/v1/admin/appeals` | 待处理申诉 | `AdminFlowTest` PASS |
| `POST /api/v1/admin/appeals/{id}/resolve` | 申诉通过/维持驳回 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/reports` | 待处理举报 | `AdminFlowTest` PASS |
| `POST /api/v1/admin/reports/{id}/resolve` | 核实下架/驳回 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/spot-checks/candidates` | 随机抽查候选 | MySQL 冒烟 PASS |
| `POST /api/v1/admin/spot-checks` | 合格/不合格 | `AdminFlowTest` PASS |
| `GET /api/v1/admin/spot-checks/history` | 抽查历史 | 代码覆盖 |
| `GET /api/v1/admin/stats` | 后台统计 | MySQL 冒烟 PASS |
| `GET /api/v1/admin/audit-logs` | 审计日志 | 代码覆盖 |
| `/admin/**` | 静态管理后台 | MySQL 冒烟 PASS |
| 发布敏感词 | `ContentSafetyService` | `ContentSafetyServiceTest` + `AdminFlowTest` PASS |

真实微信内容安全接口（`msgSecCheck`/`mediaCheckAsync`）仍待接入。

## P0-3 置顶购买与支付（TEST）

| 接口 | 实现 | 验证 |
|---|---|---|
| `GET /api/v1/pin/config` | 10 元/天、最多 30 天、总时长 60 天、分享提示 | `PinFlowTest` PASS |
| `GET /api/v1/posts/{postId}/pin` | 本人置顶状态、剩余天数、到期时间 | `PinFlowTest` PASS |
| `GET /api/v1/orders/pin` | 本人订单列表 | `PinFlowTest` PASS |
| `POST /api/v1/orders/pin` | 创建订单、TEST 支付、续费顺延 | `PinFlowTest` PASS + MySQL 冒烟 |
| 置顶时间规则 | 购买/刷新更新 `published_at/refresh_at`，不展示原始时间 | `PinFlowTest` PASS |
| 管理后台 | 待审核/举报/申诉/抽查/审计/统计 | `AdminFlowTest` + Chrome 截图验证 |

真实微信支付 v3（下单、`wx.requestPayment`、回调验签、退款）待商户参数。

## P0-4 发布媒体与有效期

| 接口/页面 | 实现 | 验证 |
|---|---|---|
| `POST /api/v1/uploads` | 图片/视频上传，类型/大小校验，本地存储 | `MediaExpiryTest` + MySQL 冒烟 |
| `GET /uploads/**` | 上传文件公开访问 | MySQL 冒烟 200 |
| `POST /api/v1/posts` | `imagesJson`、`videoUrl`、`contentFormat`、30 天 `expire_at` | `MediaExpiryTest` PASS |
| `GET /api/v1/posts/{id}` | 图片/视频/富文本/有效期/纯文本摘要 | `MediaExpiryTest` PASS |
| `GET /api/v1/me/posts` | 我的发布、状态、有效期、置顶到期 | `MediaExpiryTest` PASS |
| `POST /api/v1/posts/{id}/renew` | 过期信息重新发布，重新审核 | `MediaExpiryTest` PASS |
| `PostExpiryScheduler` | 到期信息置为 EXPIRED | `MediaExpiryTest` PASS |
| 富文本清洗 | jsoup 白名单，移除 script/iframe | `MediaExpiryTest` PASS |
| 页面 | 发布媒体/富文本、详情媒体、我的发布、首页营销条 | `wcc`/`wcsc` + tsc PASS |

OSS/COS、微信 `mediaCheckAsync`、视频转码仍待外部配置。

## P0-5 认证、客服海报与 UI

| 接口/页面 | 实现 | 验证 |
|---|---|---|
| `POST /api/v1/certifications` | 实名/企业/工厂认证提交 | `CertificationFlowTest` PASS |
| `GET /api/v1/me/certifications` | 我的认证状态 | `CertificationFlowTest` PASS |
| `GET /api/v1/admin/certifications` | 待审核认证 | `CertificationFlowTest` + Chrome 截图 |
| `POST /api/v1/admin/certifications/{id}/review` | 通过/驳回，重算标签 | `CertificationFlowTest` PASS |
| 认证标签 | `users.cert_badges` → 卡片/详情 | MySQL 冒烟 PASS |
| `GET /api/v1/config/public` | 客服海报/微信号 | MySQL 冒烟 PASS |
| 分类顺序 | V8 迁移 + 前端顺序 | MySQL 冒烟 PASS |
| 区域选择器 | 4 列分组、选中态、点击关闭、测试站过滤 | `wcc`/`wcsc` + tsc |
| 客服页/详情弹窗 | 海报长按识别/保存、加群引导 | `wcc`/`wcsc` + tsc |

认证材料私有存储/加密、真实微信支付/内容安全仍待生产加固。

## P0-6 真实微信登录/手机号

| 能力 | 实现/验证 | 结果 |
|---|---|---|
| 真实 `wx.login` | DevTools 自动化获取真实 code → `/auth/login` | PASS，真实 openid + JWT + `/me` |
| 微信 API 兼容 | text/plain JSON 解析 + 手机号 HTTP/1.1 | PASS |
| 真实手机号接口 | 无效 code → 微信真实 `invalid code` | PASS（链路通） |
| 有效手机号绑定 | 用户真机本人点击授权 | PASS（手机号已落库） |
| 真机预览 | `preview-qr.png` | 已生成，等待扫码 |
| 模拟器全链路 | 登录/发布/审核/置顶/认证/客服/首页 | PASS |
| 真实微信支付 | 商户参数未提供 | BLOCKED_EXTERNAL |

真实 AppSecret 仅存本机 `.env.local` 与 Docker 运行环境，不写入仓库。

## P0-7 “我的发布”查看修复

| 场景 | 结果 |
|---|---|
| 本人查看 PENDING/REJECTED/OFFLINE/EXPIRED | 200，返回 status |
| 匿名查看非 PUBLISHED | 404 |
| 公开查看 PUBLISHED | 200 |
| 待审核详情页 | 显示“待审核·仅自己可见”，隐藏公开操作 |
| 我的发布卡片 | 增加 contentText 摘要 |
| 自动化 | `OwnerPreviewTest` 3/3；全量 41/41 |

## P0-9 站点覆盖

| 站点 | 结果 |
|---|---|
| 广州市 7 区 | 番禺/海珠/白云/南沙/天河/增城/花都 |
| 番禺区 5 镇 | 大石/南村/南浦/石基/化龙 |
| 赣州市 6 区县 | 南康/赣县/章贡/于都/兴国/信丰 |
| 湖北省 8 市 | 武汉/黄冈/孝感/潜江/天门/仙桃/荆州/宜昌 |
| 广东省 6 市 | 佛山/中山/东莞/清远/肇庆/揭阳 |
| 验证 | V11 + `curatedBusinessSitesExist` + API 冒烟 |
