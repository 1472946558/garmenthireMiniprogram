# BLOCKERS

- `BLOCKED_EXTERNAL`：本机 MySQL 9.5 因缺少 `/opt/homebrew/opt/protobuf/lib/libprotobuf-lite.33.0.0.dylib` 无法启动；开发联调使用隔离 H2，不代表生产 MySQL 已验收。
- `BLOCKED_EXTERNAL`：真实微信 AppID、微信支付商户号/证书、内容安全和 COS 配置尚未提供。
- `WAITING_ACCEPTANCE`：T01.2 按用户要求保持等待人工确认，不自动宣布通过。
