# TEST_REPORT

更新时间：2026-12-19

## 环境

- Java 21 + Spring Boot 3.5.7
- `dev` profile + H2 内存数据库
- API：`http://127.0.0.1:18085`
- 小程序 API Base URL（开发工具）：`http://127.0.0.1:18085/api/v1`

## 已执行证据

| 检查 | 结果 |
|---|---|
| Maven 打包 | PASS |
| Flyway H2 V1/V2 | PASS |
| 首页分页 pageSize=20 | PASS，海珠区 total=49，page 1/2 返回不同 ID |
| 站点隔离 | PASS，海珠区 49 条，番禺区 6 条，无混入 |
| 分类筛选 | PASS，海珠区招工返回 8 条 |
| 审核闭环 | PASS，发布后 PENDING 不公开，审核通过后可查询 |
| 置顶排序 | PASS，PAID/FREE 有效权益在普通信息前 |
| 订单幂等 | PASS，相同 idempotencyKey 返回同一订单 |
| 客服微信配置 | PASS，接口返回 `yangxianggen` |
| 收藏切换 | PASS，POST 收藏、DELETE 取消，Feed 返回 `isFavorited` |
| 举报提交 | PASS，原因入库，重复 `clientRequestId` 返回 DUPLICATE |
| P03 列表页接口 | PASS，分类/站点/关键词参数复用 `/api/v1/posts` |
| P06 发布表单接口 | PASS，表单请求返回 `PENDING`，未审核不进入公开 Feed |

## 备注

自动刷新、下架、支付失败通知接口已实现，需在真实 MySQL 和正式微信支付条件具备后继续做生产级验收。

完整人工验收步骤见 [ACCEPTANCE_GUIDE.md](./ACCEPTANCE_GUIDE.md)，可执行接口检查见 `scripts/acceptance-t01.sh`。

## FIX-01 实测记录

| 命令/测试 | 结果 |
|---|---|
| `mvn -q test`（Java 21） | PASS，11 项执行/10 项通过，1 项 Testcontainers 集成测试因无 Docker 跳过 |
| `mvn -q -DskipTests package`（Java 21） | PASS |
| `docker compose --env-file .env.example config` | PASS |
| `docker compose --env-file .env.example up -d mysql` | PASS，MySQL 8.4.9 容器 healthy |
| `mvn -q -Dtest=MySql84FoundationIT test` | BLOCKED_EXTERNAL，Testcontainers 收到 Docker Desktop API 400；Compose 实例已完成真实验收 |
| `prod` Spring Boot 启动/Flyway | PASS，真实 MySQL v1 migration applied |
| 生产 `/api/v1/sites`、`/api/v1/categories`、`/api/v1/posts` | PASS，真实 MySQL HTTP 响应 |
| 容器重启后站点/分类查询 | PASS，6/29/6 数据保持 |
| H2 Flyway/站点/分类/JSON/并发生成键/安全拒绝测试 | PASS，仅代表隔离 dev H2 |

详细 FIX-01 证据见 [`evidence/FIX-01/ACCEPTANCE_REPORT.md`](evidence/FIX-01/ACCEPTANCE_REPORT.md)。

## FIX-01.3 实际运行记录

- 根因：8080 由 `sub2api` Docker 容器占用，localhost 与 127.0.0.1 命中同一无关服务；制衣 Java 后端未监听 8080。
- Java 21 Spring Boot 已通过隔离开发库 `garment_recruit_dev` 在 18085 启动；健康检查 UP。
- MySQL 8.4.9：公开有效子站点 28 个；每个站点 30 条，开发库合计 840 条。
- 微信开发者工具重新编译后观察到 `/categories`、`/sites`、`/posts` 均 HTTP 200/code 0；首页显示六分类、30 条番禺信息，切换海珠后显示30条海珠信息。
- 分页接口 page=2 返回 total=30、hasMore=false；首页卡片可见收藏、举报入口。
- 真实截图由本次微信开发者工具运行窗口观察取得；用户人工重启与逐站点检查仍需执行。

## FIX-01.4 后端常驻运行记录

- 新增 `server/Dockerfile`，使用 Java 21 Maven 多阶段构建和 JRE 运行镜像。
- `backend-dev` 映射宿主机 18085→容器 8080，依赖 `mysql-dev` healthy，配置 `restart: unless-stopped`。
- `bash scripts/start-dev.sh` 成功构建并启动容器，容器状态为 `Up (healthy)`。
- 执行 `docker compose restart backend-dev` 后，容器重新达到 healthy，`/categories`、`/sites`、`/posts` 均恢复 HTTP 200。
- 后续微信开发者工具只依赖 Docker 服务，不依赖宿主机 Java 进程或终端窗口。

## T01.6-A 统一首页框架与业务筛选基础

- Docker MySQL 8.4.9：PASS；Flyway V2：PASS。
- `GET /api/v1/filter-dictionaries`：RECRUIT 返回 8 个职位项，OUTSOURCE 返回 7 个外发品类，RENT_TRANSFER 返回 3 个转让类型。
- 开发库：840 条真实分页测试信息、420 条筛选关联；种子脚本可重复执行。
- Java 本机 `mvn test`：FAILED，原因是本机仅 Java 17，不支持项目要求的 release 21；Docker 构建使用 Maven + Temurin 21 成功。
- 微信开发者工具：NOT_RUN，本轮工具窗口只显示黑色渲染层，无法取得可核验页面截图。
- 三级业务池：PASS，凤阳、南村及白云区范围查询均返回真实 MySQL 信息；开发库 1860 条信息，其中三级区域 1020 条。

## T02-A 统一发布入口与动态分类表单

- 静态检查：PASS，`git diff --check` 无错误。
- 后端契约复用：PASS，表单调用现有 `POST /api/v1/posts`，专属字段使用现有 JSON 列 `posts.extra_data`。
- 业务字典复用：PASS，招工/外发/转让字段由真实字典接口加载。
- 微信开发者工具：NOT_RUN，工程窗口当前只显示黑色渲染层。
## T02-A follow-up UI correction

- `pages/publish/index` no longer renders the six category buttons inside a concrete form.
- Navigation title is set from the selected category, for example `发布招工`.
- Recruit position is a free-text field persisted as `extraData.jobPosition`.
- Site selection remains real API-backed and is presented as level-2 site followed by a generic `选择区域` picker; no `三级站点` label is shown in the form.
- `git diff --check`: PASS. WeChat DevTools visual/manual verification: NOT_RUN because the renderer remained black.
- Follow-up interaction fix: dictionary options use clickable views with selected state; resume gender uses mutually exclusive clickable views. Real option data still comes from `GET /api/v1/filter-dictionaries`, and submission persists selected IDs/names through `POST /api/v1/posts`.
- Root-cause hardening: option taps now resolve by rendered array index, then read the canonical string ID from `filterOptions`; this removes WXML dataset ID coercion from the click path.
## Wallet recharge foundation

- Docker build: PASS，Maven + Temurin 21 构建成功，`backend-dev` healthy，宿主端口 `18085`。
- Flyway: PASS，MySQL dev database applied production migration `V4__wallet_recharge`。
- `GET /api/v1/wallet/packages`、`GET /api/v1/wallet`、`GET /api/v1/wallet/orders`：HTTP 200。
- TEST adapter recharge: PASS，20 金币订单金额为 2000 分，服务端确认后余额增加 20；相同 `idempotencyKey` 重复请求未重复入账。
- Payment notification: PASS，待支付订单经服务端通知确认后入账；重复 `notificationId` 未重复增加余额。
- Database evidence: `wallets.balance_coins=70`；两笔 `RECHARGE` 流水分别为 20、50，余额后值为 20、70。
- Fixed during verification: initial order status was incorrectly inserted as `PAID`, which skipped ledger application; creation now always starts at `PENDING` and only gateway confirmation transitions to `PAID`.
- Real WeChat Pay v3 signing/decryption, merchant callback verification, `wx.requestPayment`, and real login identity are NOT_RUN/BLOCKED_EXTERNAL.
- Java 21 Docker Surefire: 12 tests run, 11 passed, 1 skipped (`MySql84FoundationIT` requires Testcontainers/Docker socket); failures 0.
- WXML regression fix: removed unsupported `.toFixed()` calls from `pages/wallet/index.wxml`; amount labels are formatted in TypeScript before rendering. JSON validation and `git diff --check` passed. DevTools reload was attempted, but the tool window remained on its existing black loading surface, so a new visual screenshot is NOT_RUN.
- Detail flow: `GET /api/v1/posts/12341?userId=1` returned HTTP 200 from MySQL; missing/offline IDs return HTTP 404. Public config returned `serviceWechatId=yangxianggen` and `assets/service-wechat-qr.jpg`.

## 2026-12-19 客户第二轮联调

- 后端 `mvn test`：51 项通过，0 失败；覆盖招工永久有效、自动审核、商家审核、置顶、商业推广联系人必填、简历地址清理和字段迁移。
- 本地 MySQL 8.4 + Flyway：V20/V21 应用成功；分类字段、筛选接口和招工到期时间检查通过。
- 生产 `api.yyfzq.cn`：健康检查 UP，Flyway 已到 V21；招工 `expire_at` 非空 0 条，简历非空地址 0 条；筛选接口已按需求返回空；字段接口已返回新字段。
- 微信开发者工具（生产接口）：检查首页、简历详情、商业推广详情、求职登记页、简历/推广发布页、发布站点选择器、微信群页和详情客服弹层。
- 仍需在微信开发者工具重新上传/提审小程序版本，线上才会展示前端改动。

## 2026-12-19 工程化与架构整理

- `npm ci && npm run verify:miniprogram`：PASS（TypeScript 类型检查 + ESLint）。
- `mvn -f server/pom.xml test`：PASS，51 项，0 失败，0 错误。
- 微信开发者工具重载项目：PASS，首页渲染正常；`pages/list`、`pages/sites` 移除后无页面注册错误。
- 新增 `.github/workflows/ci.yml`，把上述小程序检查与后端测试接入 push/PR；首次 GitHub Actions 运行（run 50482792283）两个任务均通过。

## 2026-12-19 求职登记入口修正

- `npm run verify:miniprogram`：PASS。
- 微信开发者工具：直接打开 `/pages/publish/index?categoryCode=RESUME`，确认导航标题为「求职信息」、页面为发布表单；恢复 `app.ts` 后首页正常。
- 详情页入口：卡片副标题「发布求职信息」，点击进入 RESUME 发布表单；首页「简历库」分类继续提供简历浏览。
