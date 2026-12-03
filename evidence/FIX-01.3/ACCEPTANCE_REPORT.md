# FIX-01.3 实际运行验收报告

日期：2026-12-02  
分支：`fix/mysql-production-foundation`  
状态：`WAITING_ACCEPTANCE`

## 1. 404 根因

`lsof -nP -iTCP:8080 -sTCP:LISTEN` 显示 8080 由 Docker Desktop 代理占用；`docker ps` 确认为无关容器 `sub2api`（`weishaw/sub2api:0.1.156`）。localhost 与 127.0.0.1 均访问该容器的 404 路由。制衣 Java 后端没有监听 8080。未停止该容器，项目改用独立端口 18085。

微信开发者工具导入目录是 `/Users/xiaoliao/Desktop/制衣招聘小程序`，`project.config.json` 的 `miniprogramRoot` 为 `./`；`miniapp/` 无源码，实际编译的是根目录 `app.ts`、`pages/`、`services/api.ts`。

## 2. 真实运行证据

| 项目 | 实际结果 |
|---|---|
| Java | Java 21.0.11，Spring Boot 3.5.7，PID 90795，监听 18085 |
| MySQL | MySQL 8.4.9，开发库 `garment_recruit_dev`，宿主端口 3307 |
| Flyway | 连接开发库并显示 schema version 1 up to date |
| 健康检查 | `GET /actuator/health` 返回 `{"status":"UP"}` |
| 分类 | HTTP 200，code 0，六大分类 |
| 站点 | HTTP 200，code 0，5 个公开分组、28 个有效子站点 |
| Feed | HTTP 200，海珠/番禺各 total=30 |
| 分页 | 海珠 page=2 返回 total=30、hasMore=false、无固定静态卡片 |

## 3. 开发数据隔离

开发库查询结果：公开有效站点 28 个，`开发测试-*` 信息 840 条，每个有效站点 30 条。生产库未写入本轮测试用户、信息或订单；测试站点仍隐藏。

## 4. 微信开发者工具实测

重新编译后 Console 实际观察到：

- `GET http://127.0.0.1:18085/api/v1/categories` → HTTP 200/code 0
- `GET http://127.0.0.1:18085/api/v1/sites` → HTTP 200/code 0
- `GET http://127.0.0.1:18085/api/v1/posts?siteId=3&userId=1&page=1&pageSize=20` → HTTP 200/code 0
- 首页显示六大分类、番禺区 30 条信息；选择海珠区并确认后，站点名更新为海珠区并显示海珠区 30 条信息。
- 信息卡片实际显示收藏、举报、拨打电话入口。

## 5. R01-R20

| 编号 | 结果 | 说明 |
|---|---|---|
| R01 | PASS | 分类 HTTP 200 |
| R02 | PASS | 站点 HTTP 200 |
| R03 | PASS | Feed HTTP 200 |
| R04 | PASS | 六分类可见 |
| R05 | PASS | 公开站点弹窗可见 |
| R06 | PASS | 番禺区可选并显示勾选 |
| R07 | PASS | 确定后弹窗关闭 |
| R08 | PASS | 海珠区名称更新 |
| R09 | PASS | 番禺接口返回番禺区数据 |
| R10 | PASS | 海珠接口返回海珠区数据 |
| R11 | PASS | 每站点 30 条真实数据库信息 |
| R12 | NOT_RUN | 用户需自行连续滚动到末尾确认工具体验 |
| R13 | NOT_RUN | 人为延迟接口下的快速切换未独立执行 |
| R14 | NOT_RUN | 用户需执行下拉刷新 |
| R15 | NOT_RUN | 未停止后端做异常提示验收 |
| R16 | NOT_RUN | 未执行停止后重启后点击重试 |
| R17 | WAITING_ACCEPTANCE | 已重新编译，但需用户重启工具复验 |
| R18 | PASS | 三核心接口无 404/500 |
| R19 | PASS | Java 进程保持运行，PID 文件存在 |
| R20 | NOT_RUN | 未在本轮执行受保护写操作越权测试 |

关键运行项未全部执行，因此不标记 PASS；等待人工验收。

## 6. 构建与版本

- `JAVA_HOME=...openjdk@21... mvn -q test`：退出码 0；Surefire 执行 12 项，11 通过，1 项 `MySql84FoundationIT` 因 Testcontainers Docker Desktop API 400 跳过。
- `mvn -q -DskipTests package`：由 `start-dev.sh` 执行成功。
- `docker compose --env-file .env.example config`：退出码 0。
- `git diff --check`：无代码错误；已知 3 个文档 EOF 空行提示，不影响运行。
- 当前提交：`8863874`，已推送 `origin/fix/mysql-production-foundation`；未合并 main，未创建新标签。

## 7. FIX-01.4 常驻服务整改

- 新增 `server/Dockerfile` 和 Compose `backend-dev` 服务。
- 后端容器健康状态为 healthy，端口映射 `18085:8080`。
- 容器重启后健康检查恢复，分类、站点、Feed 接口再次返回 HTTP 200。
- 该修复解决宿主机 Java 进程随终端或运行会话退出导致的 `ERR_CONNECTION_REFUSED`。
