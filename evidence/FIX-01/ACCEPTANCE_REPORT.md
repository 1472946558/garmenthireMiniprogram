# FIX-01 验收报告

日期：2026-12-02（Asia/Shanghai）
分支：`fix/mysql-production-foundation`
状态：`WAITING_ACCEPTANCE`

## 1. 基本信息

范围仅限 MySQL 8.4/生产迁移、基础约束、可靠主键、基础安全边界、自动化测试和证据整理；未进入新的独立页面开发。`v0.1.0` 标签和 `main` 历史未改写。

## 2. 实际开发结果

- 新增 `compose.yaml`、`.env.example`、生产 Flyway 路径和 H2 兼容迁移。
- 正式迁移不写测试用户、招聘信息、订单或模拟支付；初始化 6 组 29 个子站点和六类分类。
- posts、post_revisions、reports、pin_entitlements 改用数据库生成键；已删除业务代码中的 `MAX(id)` 分配。
- 增加 Spring Security 生产默认拒绝、Validation、Actuator、Testcontainers 依赖和测试。
- MySQL 真实启动/迁移/API/重启未完成，原因见 BLOCKED_EXTERNAL。

## 3. 代码证据

主要文件：`compose.yaml`、`server/pom.xml`、`server/src/main/resources/db/migration/production/V1__commercial_schema.sql`、`server/src/main/java/com/garment/recruit/security/*`、三个主键整改业务类、`server/src/test/java/com/garment/recruit/*Fix01*`。

## 4. 构建运行证据

| 命令 | 退出码 | 结果 |
|---|---:|---|
| `JAVA_HOME=...openjdk@21... mvn -q test` | 0 | 11 项执行/10 项通过；Testcontainers 1 项跳过 |
| `JAVA_HOME=...openjdk@21... mvn -q -DskipTests package` | 0 | 构建通过 |
| `docker compose --env-file .env.example config` | 0 | Compose 配置通过 |
| `docker compose --env-file .env.example up -d mysql` | 1 | BLOCKED_EXTERNAL：Docker daemon socket 不存在 |
| `mvn -q -Dtest=MySql84FoundationIT test` | 0 | 1 项跳过；Testcontainers 无 Docker 环境 |

Surefire 原始报告：`server/target/surefire-reports/`；摘要见 `tests/surefire-summary.txt`。

## 5. API 联调证据

生产 MySQL API 未执行，标记 `BLOCKED_EXTERNAL`。现有 dev H2 服务仍可返回分类、站点和 Feed，不能作为生产 MySQL 证据；响应摘要见 `api/dev-h2-response.txt`。生产未认证审核/支付通知的 MockMvc 403 证据见 Surefire 测试 `ProductionSecurityTest`。

## 6. 数据库证据

生产迁移文件已静态验证无测试用户/帖子，包含 6 个一级分组、29 个二级站点和六类分类；实际 SQL 查询、MySQL 版本、Flyway history、重启前后数据暂未执行。原因是 Docker daemon 不可用，详见 `database/docker-blocker.txt`。

## 7. 页面运行证据

本 FIX-01 只做数据库及基础工程，不新增页面。`screenshots/README.md` 明确记录本轮无页面截图，不以旧截图冒充本轮证据。

## 8. FIX01-01 至 FIX01-18

| 编号 | 验收项 | 实际结果 | 状态 |
|---|---|---|---|
| FIX01-01 | MySQL 8.4 连接 | Docker daemon 不可用 | BLOCKED_EXTERNAL |
| FIX01-02 | Flyway 全部 MySQL 迁移 | 未执行 | BLOCKED_EXTERNAL |
| FIX01-03 | 6 组 29 站点 | 生产 SQL 静态合同测试通过，MySQL 查询未执行 | WAITING_ACCEPTANCE |
| FIX01-04 | 六类名称和顺序 | dev H2 测试通过，生产 SQL静态检查通过 | PASS |
| FIX01-05 | 正式环境无测试招聘信息 | 生产迁移无帖子 INSERT；MySQL 实库未执行 | WAITING_ACCEPTANCE |
| FIX01-06 | 正式环境无测试用户 | 生产迁移无用户 INSERT；MySQL 实库未执行 | WAITING_ACCEPTANCE |
| FIX01-07 | 开发/正式数据隔离 | 配置路径已分离并有测试 | PASS |
| FIX01-08 | 并发发布无重复主键 | H2 并发生成键测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-09 | MySQL JSON 读写 | H2 JSON 审计测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-10 | 审计日志入库 | H2 JSON 审计日志测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-11 | 重启数据保留 | 未执行 | BLOCKED_EXTERNAL |
| FIX01-12 | 首页分页读 MySQL | 未执行 | BLOCKED_EXTERNAL |
| FIX01-13 | 站点隔离 | 既有 dev H2 接口验证通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-14 | 置顶有效期/排序 | 既有 dev H2 业务测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-15 | 未验签通知不开权益 | 生产安全默认拒绝测试通过；正式验签链路未完成 | WAITING_ACCEPTANCE |
| FIX01-16 | 生产禁用测试支付 | 配置/代码合同测试通过 | PASS |
| FIX01-17 | 生产无默认数据库密码 | 配置合同测试通过 | PASS |
| FIX01-18 | 未认证后台操作拒绝 | MockMvc 403 测试通过 | PASS |

统计：总 18；实际执行 16；PASS 5；WAITING_ACCEPTANCE 8；BLOCKED_EXTERNAL 5；FAIL 0；NOT_RUN 0。关键 MySQL 项未通过人工/真实环境验收，整体不得标记 PASS。

## 9. 人工验收

1. 启动 Docker Desktop，使 `docker info` 成功。
2. 在项目根目录复制 `.env.example` 为本地 `.env` 并替换本地密码，执行 `docker compose up -d mysql`。
3. 等待 `docker compose ps` 显示 `healthy`。
4. 用 `mysql` 客户端查询 `flyway_schema_history`、`sites`、`categories`、`users`、`posts`。
5. 使用 `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` 启动 Java 21 Spring Boot，调用 `/actuator/health`、`/api/v1/sites`、`/api/v1/categories`、`/api/v1/posts`。
6. 重启容器后重复查询，确认站点和配置仍在、users/posts/orders 仍为空。
7. 用无认证请求调用审核、下架、免费置顶和 `/api/v1/payment/notify`，预期 403。

## 10. 剩余问题及下一步

Docker daemon 是当前唯一立即外部阻塞。真实微信支付、JWT/RBAC、身份归属、正式支付验签和后台页面不属于本轮，已记录到 `TASKS.md`/`BLOCKERS.md`。本轮自动化条件部分满足，状态保持 `WAITING_ACCEPTANCE`；下一节点仍需先完成 FIX-01 人工验收，不能自动进入其他独立页面。
