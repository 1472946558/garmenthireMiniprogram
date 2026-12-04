# BLOCKERS

- `BLOCKED_EXTERNAL`（FIX-01-IT）：Compose MySQL 已真实通过；Testcontainers Java 客户端访问 Docker Desktop socket 时收到 API 400，单独集成测试仍跳过。
- `WAITING_ACCEPTANCE`（FIX-01）：真实 Compose MySQL、生产 Flyway、站点接口和重启持久化已通过，等待人工确认。
- `BLOCKED_EXTERNAL`（FIX-01）：真实微信支付、AppID、证书和正式安全配置仍未提供；生产配置已默认 `WECHAT`，测试支付只在 `dev` profile 可用。

- `BLOCKED_EXTERNAL`：本机 MySQL 9.5 因缺少 `/opt/homebrew/opt/protobuf/lib/libprotobuf-lite.33.0.0.dylib` 无法启动；开发联调使用隔离 H2，不代表生产 MySQL 已验收。
- `BLOCKED_EXTERNAL`：真实微信 AppID、微信支付商户号/证书、内容安全和 COS 配置尚未提供。
- `WAITING_ACCEPTANCE`：T01.2 按用户要求保持等待人工确认，不自动宣布通过。
- `WAITING_ACCEPTANCE`（FIX-01.3）：自动运行及微信开发者工具复验已通过关键项；必须由用户重新打开工具并逐站点操作确认后才能 PASS。
- `BLOCKED_EXTERNAL`（FIX-01.3-R15）：停止后端再重试场景未在本轮执行；真实 AppID/真机局域网地址仍待配置。
- `WAITING_ACCEPTANCE`（FIX-01.4）：后端已改为 Docker Compose 常驻服务并完成容器重启验证，等待微信开发者工具人工确认。
- `WAITING_ACCEPTANCE`（T01.6-A）：后端和真实 MySQL 验证已完成；本轮微信开发者工具窗口只显示黑色渲染层，页面截图与人工点击未执行，必须重新编译后人工确认。
- `WAITING_ACCEPTANCE`（T02-A）：动态发布表单代码已完成；微信开发者工具工程窗口当前黑色渲染，页面截图、键盘适配和真实提交尚未人工验证。正式写操作仍需真实微信登录/JWT。
- Wallet UI/API is implemented. Docker development uses the isolated `docker-dev` profile and TEST adapter against MySQL dev data; real WeChat Pay remains blocked until merchant ID, API v3 key, certificate/private key, notify URL and login identity are configured.
