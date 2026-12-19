# PROJECT_STATUS

## P0-27 求职登记入口修正（2026-12-19）

状态：`CODE_COMPLETE / VERIFIED`

- 详情页「求职登记」不再打开简历列表，改为直接进入 `pages/publish/index?categoryCode=RESUME` 发布求职信息。
- 卡片副标题改为「发布求职信息」；发布页 RESUME 分类的导航标题显示「求职信息」，不再显示容易误解的「简历库」。
- 移除仅由该入口使用的 `pages/resume`；简历浏览仍通过首页「简历库」分类完成。
- `npm run verify:miniprogram` 通过；微信开发者工具直接打开 RESUME 发布表单验证通过，首页恢复正常。


## P0-26 工程化与架构整理（2026-12-19）

状态：`CODE_COMPLETE / VERIFIED`

- 新增根目录 `package.json`、`tsconfig.json`、`eslint.config.mjs`，小程序支持 `npm run verify:miniprogram`（TypeScript + ESLint）。
- 统一 `IAppOption` 全局类型、请求参数类型和 `AuthUser` 类型来源，移除重复声明。
- 新增 `config/category.ts`、`config/service.ts`；首页、发布页、详情页、客服页和协议页改为复用共享配置。
- 删除无入口的 `pages/list`、`pages/sites`，小程序页面注册缩减为 15 个。
- 新增后端 `PostPublicationService`，统一发布、自动审核、商家审核、后台审核和申诉恢复的发布状态 SQL；`mvn test` 51 项全部通过。
- 新增架构说明 `docs/ARCHITECTURE.md`，并更新 `README.md` 的检查命令和目录约定。


## P0-25 代码质量修复（2026-12-19）

状态：`CODE_COMPLETE / RESCAN_PENDING`

- `minified` 开启，JS 上传压缩检查通过；`app.json` 增加 `lazyCodeLoading: requiredComponents`。
- 小程序源码移入 `miniprogram/`，文档、证据、服务端和本地预览图不再进入小程序根目录。
- 客服二维码图片压缩到 460×680，每张 64.1 KiB；小程序图片总量约 168.8 KiB，低于 200 KiB 上限。
- 需在微信开发者工具「代码质量」点击重新扫描确认三项全部通过。


## P0-24 客户第二轮需求修复（2026-12-19）

状态：`CODE_COMPLETE / PRODUCTION_VERIFIED / MINI_PROGRAM_RELEASE_PENDING`

- 默认站点改为番禺区；发布站点按 广州市 → 赣州市 → 广东省 → 湖北省 分组，仅番禺区展示三级片区。
- 简历库去掉详细地址，新增籍贯、期望薪资，按参考图重构卡片并新增「求职登记」页；删除职位筛选。
- 商业推广删除标题、商家名称、经营服务，显示并必填联系人；出租/转让删除转让筛选；裁片外发删除加工工序。
- 自动标题和正文前缀重复时不再重复显示；无标题输入的分类不展示旧标题。
- 客服页恢复为微信群页：二维码在上、客服电话居中、微信号在下；底部导航改为「微信群」，详情页底部改为「微信群」「求职登记」。
- 招工永久有效：所有审核/发布/置顶/调度路径不再给招工写入到期时间，其他分类仍保持 30 天有效期。
- 新增 Flyway V20/V21（H2 + 生产），已在本地 MySQL 和生产 MySQL 应用。
- 后端全量测试 **51 项通过**；生产 `api.yyfzq.cn` 健康检查 UP，核心接口已实测。
- 微信开发者工具已使用生产接口检查首页、简历/推广详情、求职登记、发布表单、站点选择器、微信群页与客服弹层。
- 需要重新上传小程序版本，客户才会在线上看到前端改动。

详细记录见 [`docs/CLIENT_ROUND_2026-12-19.md`](docs/CLIENT_ROUND_2026-12-19.md)。


## P0-1 登录与身份（2026-12-04）

状态：`CODE_COMPLETE / REAL_LOGIN_PASS`

- 新增微信登录、手机号绑定、JWT 鉴权过滤器、`/api/v1/me`。
- 发布/收藏/举报/钱包/置顶订单改为读取 JWT 用户，移除客户端 `userId=1`。
- 未登录电话脱敏，登录后完整展示。
- 前端新增登录页、token 注入、个人中心登录态和登录门禁。
- 后端 19 项测试通过；本机接口冒烟通过（登录、脱敏电话、完整电话、手机号绑定、钱包、发布归属）。
- 真实微信 `code2Session` 已验证（见 P0-6）；手机号本人授权待真机；管理员登录与审核后台属于 P0-2。

详细记录见 [`docs/P0-1_AUTH.md`](docs/P0-1_AUTH.md)。

## P0-2 审核与后台（2026-12-04）

状态：`CODE_COMPLETE / WAITING_MANUAL_UI_ACCEPTANCE`

- 新增管理员登录与超级管理员/运营管理员角色，用户 token 不能访问管理接口。
- 新增待审核列表/详情、通过/驳回 R01–R10、用户申诉、客户抽查、举报处理、概览统计、审计日志。
- 新增本地敏感词预审；否定语境（如“不收取押金”）放行。
- 新增静态 Web 管理后台 `/admin/`：登录、待审核、举报、申诉、抽查、审计。
- H2 全量测试 29 项通过；MySQL dev 已升到 V6，管理员登录、审核通过、抽查候选、敏感词拦截和静态页面均冒烟通过。
- 真实微信内容安全接口、后台浏览器视觉验收、生产管理员强密码配置仍待完成。

详细记录见 [`docs/P0-2_REVIEW_ADMIN.md`](docs/P0-2_REVIEW_ADMIN.md)。

## P0-3 置顶购买与支付（2026-12-04）

状态：`CODE_COMPLETE_WITH_TEST_PAYMENT / 首期免费，真实微信支付后置`

- 新增置顶购买页：滑动 1–30 天、10 元/天、实时总价、预计到期。
- 新增置顶状态、订单列表、TEST 支付闭环；购买/续费更新最新展示时间。
- 新增我的订单页、本人信息卡片/详情页置顶入口、详情页分享。
- 33 项后端测试通过；MySQL dev 实测订单 PAID、权益生效、公开置顶、剩余天数与订单列表。
- 修复 MySQL `audit_logs.detail` JSON 校验问题。
- 真实微信支付 v3、商户证书/回调验签/退款仍待商户参数。

详细记录见 [`docs/P0-3_PIN_PAYMENT.md`](docs/P0-3_PIN_PAYMENT.md)。

## P0-4 发布媒体与有效期（2026-12-04）

状态：`CODE_COMPLETE / OSS_AND_MEDIA_SECURITY_PENDING`

- 发布支持最多 6 张图片、1 个 ≤60 秒视频、纯文本/富文本。
- 本地存储 `/uploads/**` + Docker 命名卷；正式 OSS/COS 待接。
- 富文本后端 jsoup 白名单过滤，详情 `rich-text` 渲染，列表纯文本摘要。
- 信息 30 天有效期、到期调度下架、置顶覆盖有效期、过期重新发布。
- 我的发布页、首页营销条、我的发布入口。
- 36 项后端测试通过；MySQL dev 升到 V7，上传/带图发布/30 天有效期冒烟通过。

详细记录见 [`docs/P0-4_MEDIA_EXPIRY.md`](docs/P0-4_MEDIA_EXPIRY.md)。

## P0-5 认证、客服海报与 UI 收尾（2026-12-04）

状态：`CODE_COMPLETE / PRIVATE_CERT_STORAGE_AND_MANUAL_UI_PENDING`

- 分类顺序落库并同步前端：招工 → 裁片外发 → 寻找货源 → 出租/转让 → 简历库 → 商业推广。
- 区域选择器选中态、点击即关闭、测试站过滤；首页镇标签保留。
- 实名/企业/工厂认证、用户认证页、后台认证审核、信息卡片/详情认证标签。
- 客服海报图接入客服页和详情弹窗，支持长按/保存。
- 38 项后端测试通过；MySQL dev 升到 V9，分类顺序、客服海报、认证标签冒烟通过；后台认证 tab 截图验证。
- 认证材料私有存储/加密、真实支付/内容安全、真机验收仍待完成。

详细记录见 [`docs/P0-5_CERTIFICATION_UI.md`](docs/P0-5_CERTIFICATION_UI.md)。

## P0-6 真实微信登录/手机号/真机验收（2026-12-05）

状态：`REAL_LOGIN_PASS / REAL_PHONE_PASS / REAL_PAY_BLOCKED_EXTERNAL`

- 真实 AppID + AppSecret 已注入 Docker；真实 `wx.login` code 换取 openid、JWT、`/me` 全部通过。
- 微信 API `text/plain` JSON、手机号 412 两个兼容问题已修复。
- 真实手机号接口链路已验证；用户已在真机完成本人授权，手机号已绑定并可经 `/me` 读取。
- 模拟器真实登录全链路：发布、审核、图片、认证标签、置顶页、客服海报、首页分类均通过。
- 真机登录/手机号授权已通过；真实微信支付仍待商户参数。
- 真实微信支付仍待商户参数。

详细记录见 [`docs/REAL_DEVICE_ACCEPTANCE.md`](docs/REAL_DEVICE_ACCEPTANCE.md)。

## P0-23 微信隐私保护指引修复（2026-12-14）

状态：`WAIT_PLATFORM_GUIDE`

- 审核驳回原因是微信后台「用户隐私保护指引」未逐项写清，不是代码空白。
- 小程序内隐私政策已与代码对齐：删除相册/剪切板声明，保留手机号、摄像头、麦克风、选中的文件、照片视频、身份证、地址、发布内容、认证联系信息。
- 已整理后台填写文本：`docs/WECHAT_PRIVACY_GUIDE.md`。
- 需要先在微信后台保存隐私保护指引，再上传 1.4.0 并提交审核。

## P0-22 发布表单/一键审核/站点收口（2026-12-14）

状态：`CODE_COMPLETE / LOCAL_VERIFIED`

- 商家和后台增加「一键通过无图无视频机器通过」，作者手机号必须已绑定；图片/视频始终人工。
- 招工隐藏职位筛选。
- 标题、联系人、电话、地址改为选填。
- 删除发布费用、联系方式说明、地址必填提示。
- 简历库隐藏图片/视频；出租/转让和寻找货源删除指定字段。
- 客服改为电话 17771276945，删除微信二维码。
- 我的发布显示驳回原因。
- V18 字段迁移、V19 旧广东子站点清理。
- 全量测试 48 项通过。

详细记录见 [`docs/FORM_AND_APPROVAL_CHANGES.md`](docs/FORM_AND_APPROVAL_CHANGES.md)。

## P0-21 老板置顶与刷新（2026-12-13）

状态：`CODE_COMPLETE`

- 管理后台内容列表增加置顶 30 天/取消置顶/刷新。
- 商家管理页老板可置顶/取消置顶/刷新。
- 刷新更新排序时间；首页每 60 秒自动刷新，并保留下拉刷新。
- 生产管理员置顶/刷新/取消置顶接口已实测。
- 全量测试 47 项通过。

详细记录见 [`docs/PIN_REFRESH.md`](docs/PIN_REFRESH.md)。

## P0-20 站点选择顺序调整（2026-12-13）

状态：`CODE_COMPLETE`

- 广州市第一、赣州市第二、广东省第三、湖北省第四。
- V17 把广东省做成真实分组，佛山等 6 市归入其下。
- 关闭客户没说的南海、顺德、小榄、常平、海珠/白云三级站点等。
- 只保留番禺区大石、南村、南浦、石基、化龙。
- 生产 V17 已应用，区域选择已验证。
- 全量测试 47 项通过。

详细记录见 [`docs/SITE_ORDER.md`](docs/SITE_ORDER.md)。

## P0-19 用户协议/隐私政策补齐（2026-12-12）

状态：`CODE_COMPLETE / WAIT_RESUBMIT`

- 新增用户服务协议、隐私政策页面。
- 登录页协议文字可点击，未勾选不能登录。
- 隐私政策覆盖登录标识、手机号、发布内容、认证材料、设备日志、相册/剪切板/摄像头/麦克风、第三方、存储、用户权利等。
- 个人中心增加协议入口。
- 需要重新上传并提交审核。

详细记录见 [`docs/AGREEMENT_PRIVACY.md`](docs/AGREEMENT_PRIVACY.md)。

## P0-18 微信审核登录页“微信”字样修复（2026-12-12）

状态：`CODE_COMPLETE / WAIT_RESUBMIT`

- 登录页移除“微信一键登录/微信手机号一键绑定”等字样。
- 手机号授权按钮改为“手机号快捷登录”。
- 登录错误提示、个人中心登录按钮、新用户昵称去除“微信”。
- V15 迁移把存量“微信用户”昵称改为“用户”。
- 后端已部署，健康检查 UP。
- 需要重新上传小程序并提交审核。

详细记录见 [`docs/WECHAT_REVIEW_LOGIN.md`](docs/WECHAT_REVIEW_LOGIN.md)。

## P0-17 页面分享与落地页（2026-12-11）

状态：`CODE_COMPLETE`

- 首页/列表页补 `onShareAppMessage`、`onShareTimeline`。
- 首页/列表卡片增加分享按钮，分享落地到对应详情。
- 列表页分享保留站点/分类筛选。
- 待审核本人预览仍隐藏分享。
- 需要重新上传小程序版本。

详细记录见 [`docs/SHARE.md`](docs/SHARE.md)。

## P0-16 手机号商家/老板身份（2026-12-11）

状态：`PRODUCTION_ENABLED`

- 新增 `merchant_accounts` 手机号白名单：17771276945、15118831785，角色 OWNER。
- 微信手机号授权后 `/me` 返回 `merchantRole`；个人中心出现「商家管理」。
- 商家管理可查看全部未删除内容，通过/驳回/下架/删除。
- 所有商家接口重新校验手机号，不依赖前端。
- 新增「绑定/更换手机号」入口。
- 生产 V14 已应用；商家角色接口已实测；全量测试 47 项通过。

详细记录见 [`docs/MERCHANT_ROLE.md`](docs/MERCHANT_ROLE.md)。

## P0-15 六大业务字段动态管理（2026-12-11）

状态：`CODE_COMPLETE / FIELD_CRUD_ENABLED`

- 新增 `category_fields`，管理员可新增/编辑/启用/删除六类业务字段。
- 支持 TEXT / TEXTAREA / NUMBER / SELECT、必填、排序、下拉选项。
- 前台发布页和详情页改为按后台字段配置动态渲染。
- 后端校验必填业务字段。
- 生产 V13 已应用；后台「字段管理」页面已验证。
- 全量测试 46 项通过。

详细记录见 [`docs/CATEGORY_FIELDS.md`](docs/CATEGORY_FIELDS.md)。

## P0-14 六类信息商用 CRUD（2026-12-11）

状态：`CODE_COMPLETE / ADMIN_UI_VERIFIED`

- 用户：新增、查看、编辑、删除、过期重发；编辑后重新审核。
- 管理后台新增“内容管理”：管理员新增/编辑/删除/查看，直接发布并写审计。
- 六类业务共用真实接口，通过分类和 `extraData` 区分。
- 删除为软删除 `DELETED`，首页/我的发布/admin 列表不再展示。
- 后台内容管理页面已用无头 Chrome 验证。
- 全量测试 45 项通过。

详细记录见 [`docs/COMMERCIAL_CRUD.md`](docs/COMMERCIAL_CRUD.md)。

## P0-13 低风险发帖自动通过（2026-12-11）

状态：`PRODUCTION_ENABLED / SAFE_LANE`

- 无图片、无视频、手机号已绑定、微信文本 PASS、无举报/驳回/重复，自动 PUBLISHED。
- 每天最多 3 条自动通过；超出、带图/视频、REVIEW/RISKY/ERROR 转人工。
- 自动通过写审计日志 `AUTO_APPROVE_LOW_RISK`。
- 前端提交成功弹窗区分“发布成功/提交审核”。
- 生产实测无图信息自动发布；测试数据已清理。
- 全量测试 43 项通过。

详细记录见 [`docs/AUTO_APPROVE_LOW_RISK.md`](docs/AUTO_APPROVE_LOW_RISK.md)。

## P0-12 微信内容安全接入（2026-12-11）

状态：`TEXT_ENABLED / MEDIA_CALLBACK_READY`

- 文本 `msgSecCheck` v2 已接入发布流程；风险文本直接拒绝。
- 图片 `mediaCheckAsync` v2 已接入；异步回调端点 `/api/v1/wechat/media-check-callback` 支持 GET 验证和 POST 结果。
- 机器状态写 `posts.security_status` 和 `post_security_checks`；后台显示，RISKY 禁止通过。
- 生产服务器已实测 `msgSecCheck` 可用；V12 迁移已应用。
- 等待微信后台配置消息推送 URL/Token（明文 JSON）。

详细记录见 [`docs/WECHAT_CONTENT_SECURITY.md`](docs/WECHAT_CONTENT_SECURITY.md)。

## P0-11 生产环境已部署（2026-12-11）

状态：`LIVE / HTTPS_VERIFIED`

- 服务器：阿里云 ECS `8.138.181.206`，Alibaba Cloud Linux 3。
- 域名：`api.yyfzq.cn`，DNS A 记录已生效。
- Docker：后端 + MySQL + Caddy 常驻；只暴露 80/443。
- 数据库：生产库 Flyway V1–V11 全部应用，管理员 admin/ops 已创建。
- HTTPS：Caddy 已签发证书；`/actuator/health`、`/admin/`、分类/站点/客服配置均 200。
- 小程序 `config/api.ts` 已切 `production=https://api.yyfzq.cn/api/v1`。
- 待做：微信后台添加 request/uploadFile/downloadFile 域名；真机验收；认证材料私有化。

## P0-10 服务器生产部署包（2026-12-10）

状态：`DEPLOY_KIT_READY`

- 新增 `deploy/docker-compose.prod.yml`：MySQL + 后端 + Caddy，只暴露 80/443。
- 新增 `deploy/Caddyfile`：自动申请 HTTPS 证书。
- 新增 `deploy/env.prod.example`：域名、数据库、JWT、管理员、微信参数模板。
- 新增 `docs/SERVER_DEPLOYMENT_BEGINNER.md`：域名解析、端口、Docker、HTTPS、微信域名、备份、更新。
- 真实服务器/域名部署等待客户执行；生产密钥不提交 Git。

## P0-9 站点覆盖调整（2026-12-07）

状态：`CODE_COMPLETE / DATA_MIGRATED`

- 按客户清单落库：广州 7 区、番禺 5 镇、赣州 6 区县、湖北 8 市、广东 6 市。
- 停用黄埔/新塘/狮岭/新桥/汉川/湖北/测试站等未列入站点。
- 清远/肇庆/揭阳增加“全市”二级入口；首页显示城市名。
- V11 迁移已应用 MySQL；42 项测试通过。

详细记录见 [`docs/SITE_COVERAGE.md`](docs/SITE_COVERAGE.md)。

## P0-8 首期免费上线（2026-12-05）

状态：`CODE_COMPLETE / MONETIZATION_DISABLED`

- 客户确认首期不收费，付费置顶/充值/真实微信支付后置。
- 后端 `app.monetization-enabled=false`：置顶/充值下单直接拒绝，价格接口返回 0。
- 前端隐藏置顶营销条、金币充值、我的订单、置顶/续费入口；发布费用显示“免费”。
- 保留订单/支付/权益代码，后续设置 `MONETIZATION_ENABLED=true` 并改前端开关即可恢复。
- 42 项测试通过，含免费模式拒绝付费接口。

详细记录见 [`docs/FREE_LAUNCH_MODE.md`](docs/FREE_LAUNCH_MODE.md)。

## P0-7 “我的发布”待审/驳回查看 404 修复（2026-12-05）

状态：`CODE_COMPLETE / TESTS_PASS`

- 根因：详情接口只查 PUBLISHED，但我的发布包含 PENDING/REJECTED/OFFLINE/EXPIRED。
- 已改为公开可见或本人可见；匿名仍 404。
- 详情页增加仅自己可见状态提示，预览态隐藏收藏/举报/分享/置顶。
- 我的发布卡片增加正文摘要（contentText）。
- OwnerPreviewTest 3 项；全量 41 项通过。

详细记录见 [`docs/P0-7_OWNER_PREVIEW.md`](docs/P0-7_OWNER_PREVIEW.md)。

生产加固（认证私有化/加密、COS、内容安全、HTTPS、支付）操作教程见 [`docs/FROM_DEMO_TO_ONLINE_GUIDE.md`](docs/FROM_DEMO_TO_ONLINE_GUIDE.md)。

更新时间：2026-12-05

代码版本：`fix/mysql-production-foundation`（保留 `v0.1.0`，未合并 main）

## FIX-01.3 状态

`WAITING_ACCEPTANCE`：已修复实际运行环境 404；8080 为无关 `sub2api` 容器，开发联调改用 `127.0.0.1:18085`，微信开发者工具已观察到三个核心接口 HTTP 200、六大分类、站点弹窗及海珠/番禺真实数据。等待用户重新操作确认，未标记 PASS。

## FIX-01.4 状态

`WAITING_ACCEPTANCE`：Java 后端已改为 Docker Compose `backend-dev` 常驻服务，配置 MySQL healthy 依赖、容器健康检查和 `restart: unless-stopped`；容器重启后核心接口恢复正常。

## FIX-01 状态

分支：`fix/mysql-production-foundation`；状态：`WAITING_ACCEPTANCE`。

本轮完成生产迁移路径、站点/分类基线、数据库生成主键、生产安全默认拒绝、Docker Compose 及自动化测试基础。Docker 已启动并完成真实 MySQL 8.4、Flyway、站点查询、重启持久化和生产接口验证；Testcontainers 仍因 Java 客户端与 Docker Desktop socket API 不兼容而单独跳过。

## T01.6-A 状态

`WAITING_ACCEPTANCE`：已完成统一首页分类切换基础、后端业务筛选字典、招工/外发/转让筛选接口和首页真实接口接入。Docker MySQL 8.4、Flyway、筛选接口和分页查询已实际验证；微信开发者工具窗口本轮无法取得有效渲染画面，需用户重新编译后人工确认。

已补充 V3 三级业务区域元数据与海珠/番禺/白云客户指定区域；开发库现有 1860 条信息，三级区域每个 30 条，可验证凤阳、南村、白云范围等独立信息池。

收费边界已确认并仅记录为后续节点规则：招工、商业推广发布 10 元/次；简历库免费发布；置顶独立收费；出租/转让、裁片外发、寻找货源暂不启用收费。

## T02-A 状态

`WAITING_ACCEPTANCE`：统一发布页已改为六类动态表单；进入具体表单后隐藏六类切换按钮，顶部导航标题按入口显示“招工”等，表单标题显示“发布招工”等；招工职位改为手写输入，站点改为“发布站点→选择区域”两级连续选择。专属字段写入现有 `posts.extra_data`，图片、编辑、支付和开发者工具截图验收尚未执行。

最新修正：发布站点收敛为单行入口，点击后使用 `/sites` 与 `/sites/{id}/children` 展示两级站点选择弹层；修复 `pages/publish/index.ts` 中重复 `const code` 导致的微信开发者工具编译错误。

界面精简：删除发布表单内部重复的返回箭头、分类标题和更多菜单行，保留微信原生顶部导航栏。

交互修正：出租/转让与裁片外发字典选项改为可点击单选视图，简历库性别改为可点击互斥单选视图，避免微信原生 button 在表单内出现点击区域和文字渲染异常。

## T01.2 状态

`WAITING_ACCEPTANCE`

本轮已完成首页动态信息流及其必要后端闭环，但仍等待客户人工验收。开发预览使用隔离 H2 数据库，正式 MySQL、微信登录、真实微信支付和正式 AppID 仍属于外部条件。

## 已完成

- 首页按站点、分类、关键词查询，首次 20 条，上拉分页，下拉刷新，`hasMore`，去重和旧请求保护。
- 站点与分类顺序按最新需求调整；底部导航为首页、发信息、客服微信、我的。
- 发布、审核通过/驳回、下架接口与首页公开查询使用同一套 `posts` 数据。
- 有效免费/付费置顶权益判断、排序、价格配置、测试支付订单幂等、免费置顶和自动刷新任务。
- H2 开发迁移含 49 条海珠区信息、6 条番禺区信息及审核/置顶边界数据。

## 用户端主链路推进

- P03 `pages/list/index` 已从占位页改为真实站点/分类/关键词筛选和分页列表。
- P05 `pages/publish-type/index` 六类入口已可进入统一 P06 发布表单。
- 新增 P06 `pages/publish/index`：分类、站点、标题、正文、地址和联系人字段校验，提交后调用真实发布接口并进入 `PENDING`。
- P04 详情页已接入收藏和举报；首页卡片也可收藏/举报。
- P07 微信登录、P08/P09/P10/P11/P12 仍待继续开发。

## 当前阻塞

- 本机 Homebrew MySQL 无法启动：缺少 `libprotobuf-lite.33.0.0.dylib`。
- 小程序正式名称为“衣衣服装圈”，AppID 已写入 `project.config.json`；AppSecret 仅保存在本机 `.env.local`，未提交 Git。支付商户号、支付证书和内容安全配置仍待提供；本地开发环境接口已改为 18085，真机仍需使用局域网地址配置。
金币充值基础闭环已加入：充值页、套餐、订单、余额、钱包流水和幂等支付通知接口已实现；当前开发环境可使用隔离 TEST 支付适配器，正式微信支付仍需商户配置和真实登录身份。

本次执行已将 `backend-dev` 切换为独立 `docker-dev` profile：仍连接 MySQL 开发库，但仅开发 profile 开放钱包联调和 TEST 支付适配器；生产 profile 继续拒绝未认证钱包写操作并禁用测试支付。

钱包页面编译问题已定位并修复：微信 WXML 不支持模板内调用 `.toFixed()`，金额已改为 TypeScript 预计算字段；开发者工具重新加载仍停留黑色界面，视觉截图待后续人工复验。

详情页已改为调用 `GET /api/v1/posts/{id}` 单条真实接口，增加分类专属字段、图片位、反诈提示、客服微信入口和二维码弹窗；客服信息由 `/api/v1/config/public` 返回。
