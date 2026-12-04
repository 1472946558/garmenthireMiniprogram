# 项目验收总览

## FIX-01

- 分支：`fix/mysql-production-foundation`
- 状态：`WAITING_ACCEPTANCE`
- 自动化结果：H2/MockMvc/静态合同测试通过；MySQL 8.4 Testcontainers 因 Docker daemon 不可用而 `BLOCKED_EXTERNAL`。
- 逐项报告：[FIX-01 验收报告](../evidence/FIX-01/ACCEPTANCE_REPORT.md)

## FIX-01.3

## T01.6-A

当前状态：`WAITING_ACCEPTANCE`。自动化接口与真实 MySQL 已验证；需在微信开发者工具重新编译后人工点击六类分类、筛选项和站点切换。

## T02-A

当前状态：`WAITING_ACCEPTANCE`。六类动态发布表单及真实发布接口接入已完成；页面截图、键盘适配、图片上传、编辑回填和分类详情由后续节点继续验收。

- 状态：`WAITING_ACCEPTANCE`
- 实际根因：8080 被无关 `sub2api` 容器占用；制衣开发后端独立使用 18085。
- 启动：`bash scripts/start-dev.sh`
- 检查：`bash scripts/check-dev.sh`
- 停止：`bash scripts/stop-dev.sh`（只停止本项目 PID 文件记录的 Java）
- 证据：[FIX-01.3 验收报告](../evidence/FIX-01.3/ACCEPTANCE_REPORT.md)

## FIX-01.4

- 后端由 Docker Compose `backend-dev` 常驻运行，宿主端口 `18085`。
- 启动：`bash scripts/start-dev.sh`
- 检查：`bash scripts/check-dev.sh`
- 停止后端：`bash scripts/stop-dev.sh`
- 查看日志：`docker compose --env-file .env.example logs -f backend-dev`
- Docker Desktop 需要设置为登录时自动启动，否则 Docker 本身未启动时服务无法恢复。

## 当前版本

- 版本：`v0.1.0`
- 分支：`main`
- 状态：`WAITING_ACCEPTANCE`

## 用户端页面状态

| 编号 | 路由 | 状态 | 说明 |
|---|---|---|---|
| P01 | `pages/home/index` | WAITING_ACCEPTANCE | 动态 Feed、站点/分类/关键词、分页、刷新、收藏、举报、置顶 |
| P02 | `pages/sites/index` | WAITING_ACCEPTANCE | 启用站点选择 |
| P03 | `pages/list/index` | WAITING_ACCEPTANCE | 真实筛选和分页列表 |
| P04 | `pages/detail/index` | WAITING_ACCEPTANCE | 详情、联系、收藏、举报 |
| P05 | `pages/publish-type/index` | WAITING_ACCEPTANCE | 六类发布入口 |
| P06 | `pages/publish/index` | WAITING_ACCEPTANCE | 统一表单，提交后进入 PENDING |
| P07–P12 | — | TODO | 登录、我的、订单和独立举报页待开发 |

## 管理端页面状态

A01–A09 管理后台尚未完成，当前只提供部分后端审核、置顶、订单和举报业务接口，不能视为后台验收通过。

## 验收入口

- 人工步骤：[ACCEPTANCE_GUIDE.md](../ACCEPTANCE_GUIDE.md)
- 自动检查：`bash scripts/acceptance-t01.sh`
- T01.2 逐项报告：[ACCEPTANCE_T01_2.md](../ACCEPTANCE_T01_2.md)
