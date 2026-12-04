# PROJECT_STATUS

更新时间：2026-12-02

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

`WAITING_ACCEPTANCE`：统一发布页已改为六类动态表单，专属字段写入现有 `posts.extra_data`，站点/三级站点和业务字典复用真实接口；图片、编辑、支付和开发者工具截图验收尚未执行。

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
