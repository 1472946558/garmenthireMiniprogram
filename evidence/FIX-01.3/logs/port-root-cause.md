# FIX-01.3 端口根因记录

```text
lsof -nP -iTCP:8080 -sTCP:LISTEN
com.docke ... TCP 127.0.0.1:8080 (LISTEN)

docker ps
sub2api  weishaw/sub2api:0.1.156  127.0.0.1:8080->8080/tcp

project Java
PID 90795  java -jar server/target/garment-recruit-server-0.1.0-SNAPSHOT.jar --server.port=18085
```

未停止 `sub2api`，避免影响其他项目。
