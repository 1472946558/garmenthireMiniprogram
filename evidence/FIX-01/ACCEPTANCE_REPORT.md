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
- MySQL 8.4 真实启动、迁移、API 和重启验证已完成；Testcontainers 单测仍因 Docker Desktop API 兼容问题跳过。

## 3. 代码证据

主要文件：`compose.yaml`、`server/pom.xml`、`server/src/main/resources/db/migration/production/V1__commercial_schema.sql`、`server/src/main/java/com/garment/recruit/security/*`、三个主键整改业务类、`server/src/test/java/com/garment/recruit/*Fix01*`。

## 4. 构建运行证据

| 命令 | 退出码 | 结果 |
|---|---:|---|
| `JAVA_HOME=...openjdk@21... mvn -q test` | 0 | 11 项执行/10 项通过；Testcontainers 1 项跳过 |
| `JAVA_HOME=...openjdk@21... mvn -q -DskipTests package` | 0 | 构建通过 |
| `docker compose --env-file .env.example config` | 0 | Compose 配置通过 |
| `docker compose --env-file .env.example up -d mysql` | 0 | MySQL 8.4.9 healthy |
| `mvn -q -Dtest=MySql84FoundationIT test` | 0 | Testcontainers API 400，1 项跳过；Compose 实例已完成真实验收 |

Surefire 原始报告：`server/target/surefire-reports/`；摘要见 `tests/surefire-summary.txt`。

## 5. API 联调证据

生产 MySQL API 已执行，响应见 `api/mysql-production-response.txt`。现有 dev H2 响应仅作为开发对照，见 `api/dev-h2-response.txt`。生产未认证审核/支付通知真实 HTTP 均返回 403。

## 6. 数据库证据

生产 MySQL 实际查询确认版本 8.4.9、Flyway v1、6 个一级分组、29 个二级站点、6 个分类，users/posts/payment_orders 均为 0；容器重启后站点和分类数据保持。详见 `database/mysql-query-after-restart.txt`。

## 7. 页面运行证据

本 FIX-01 只做数据库及基础工程，不新增页面。`screenshots/README.md` 明确记录本轮无页面截图，不以旧截图冒充本轮证据。

## 8. FIX01-01 至 FIX01-18

| 编号 | 验收项 | 实际结果 | 状态 |
|---|---|---|---|
| FIX01-01 | MySQL 8.4 连接 | MySQL 8.4.9，Spring Boot 成功连接 | PASS |
| FIX01-02 | Flyway 全部 MySQL 迁移 | production v1 成功执行 | PASS |
| FIX01-03 | 6 组 29 站点 | MySQL 查询为 6/29 | PASS |
| FIX01-04 | 六类名称和顺序 | dev H2 测试通过，生产 SQL静态检查通过 | PASS |
| FIX01-05 | 正式环境无测试招聘信息 | MySQL posts=0 | PASS |
| FIX01-06 | 正式环境无测试用户 | MySQL users=0 | PASS |
| FIX01-07 | 开发/正式数据隔离 | 配置路径已分离并有测试 | PASS |
| FIX01-08 | 并发发布无重复主键 | H2 并发生成键测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-09 | MySQL JSON 读写 | audit_logs JSON_OBJECT 写入并 JSON_EXTRACT 读取成功 | PASS |
| FIX01-10 | 审计日志入库 | FIX01_JSON_TEST 事务写入、查询并清理成功 | PASS |
| FIX01-11 | 重启数据保留 | 重启后 6/29/6 保持 | PASS |
| FIX01-12 | 首页分页读 MySQL | 真实接口返回空分页 | PASS |
| FIX01-13 | 站点隔离 | 既有 dev H2 接口验证通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-14 | 置顶有效期/排序 | 既有 dev H2 业务测试通过；MySQL未执行 | WAITING_ACCEPTANCE |
| FIX01-15 | 未验签通知不开权益 | 生产安全默认拒绝测试通过；正式验签链路未完成 | WAITING_ACCEPTANCE |
| FIX01-16 | 生产禁用测试支付 | 配置/代码合同测试通过 | PASS |
| FIX01-17 | 生产无默认数据库密码 | 配置合同测试通过 | PASS |
| FIX01-18 | 未认证后台操作拒绝 | 真实 HTTP 审核/支付通知均 403 | PASS |

统计：总 18；实际执行 18；PASS 13；WAITING_ACCEPTANCE 3；BLOCKED_EXTERNAL 2；FAIL 0；NOT_RUN 0。Testcontainers 单测仍因 Docker Desktop API 兼容问题跳过，整体保持 `WAITING_ACCEPTANCE`。

## 9. 人工验收

1. Docker Desktop 已启动，确认 `docker info` 成功。
2. 在项目根目录复制 `.env.example` 为本地 `.env` 并替换本地密码，执行 `docker compose up -d mysql`。
3. 等待 `docker compose ps` 显示 `healthy`。
4. 用 `mysql` 客户端查询 `flyway_schema_history`、`sites`、`categories`、`users`、`posts`。
5. 使用 `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` 启动 Java 21 Spring Boot，调用 `/actuator/health`、`/api/v1/sites`、`/api/v1/categories`、`/api/v1/posts`。
6. 重启容器后重复查询，确认站点和配置仍在、users/posts/orders 仍为空。
7. 用无认证请求调用审核、下架、免费置顶和 `/api/v1/payment/notify`，预期 403。

## 10. 剩余问题及下一步

Testcontainers Java 客户端与当前 Docker Desktop socket API 兼容性是剩余工程阻塞；真实微信支付、JWT/RBAC、身份归属、正式支付验签和后台页面不属于本轮。生产 Compose 验收已完成，本轮状态保持 `WAITING_ACCEPTANCE`，等待人工确认后才能进入其他独立页面。
