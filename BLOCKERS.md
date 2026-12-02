# BLOCKERS

- `BLOCKED_EXTERNAL`（FIX-01）：Docker CLI 29.4.0 已安装，但 Docker daemon socket `/Users/xiaoliao/.docker/run/docker.sock` 不存在；MySQL 8.4 容器、真实迁移、重启持久化、MySQL API 和 Testcontainers 无法在本机执行。
- `WAITING_ACCEPTANCE`（FIX-01）：H2 开发测试已通过；不能替代真实 MySQL 生产验收。
- `BLOCKED_EXTERNAL`（FIX-01）：真实微信支付、AppID、证书和正式安全配置仍未提供；生产配置已默认 `WECHAT`，测试支付只在 `dev` profile 可用。

- `BLOCKED_EXTERNAL`：本机 MySQL 9.5 因缺少 `/opt/homebrew/opt/protobuf/lib/libprotobuf-lite.33.0.0.dylib` 无法启动；开发联调使用隔离 H2，不代表生产 MySQL 已验收。
- `BLOCKED_EXTERNAL`：真实微信 AppID、微信支付商户号/证书、内容安全和 COS 配置尚未提供。
- `WAITING_ACCEPTANCE`：T01.2 按用户要求保持等待人工确认，不自动宣布通过。
