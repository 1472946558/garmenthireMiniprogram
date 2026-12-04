# T01.6-A 运行命令

- `bash scripts/start-dev.sh`：退出码 0，backend-dev healthy，核心接口检查完成。
- Docker MySQL 查询：退出码 0，MySQL 8.4.9 与字典/种子数据查询成功。
- `mvn -q test`（本机 server）：失败；原因是本机 Java 17 不支持 release 21。Docker 构建使用 Maven + Temurin 21 成功。
