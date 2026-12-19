# 衣衣服装圈

项目由三部分组成：

- `miniprogram/`：微信原生小程序（TypeScript + WXML + WXSS）。微信开发者工具打开仓库根目录，`project.config.json` 已通过 `miniprogramRoot` 指向该目录。
- `server/`：Java 21 / Spring Boot 后端，Flyway 迁移位于 `server/src/main/resources/db/migration`。
- `docs/`、`evidence/`：需求、部署、验收记录及历史截图，不参与小程序打包。

## 常用命令

```bash
# 后端测试
mvn -f server/pom.xml test

# 本地 MySQL + 后端容器（需要 Docker）
./scripts/start-dev.sh

# 微信开发者工具（本机已安装时）
/Applications/wechatwebdevtools.app/Contents/MacOS/cli open --project "$PWD"
```

生产接口：`https://api.yyfzq.cn/api/v1`。

## 小程序发布

1. 用微信开发者工具打开仓库根目录。
2. 确认 `project.config.json` 中 `miniprogramRoot` 为 `miniprogram/`。
3. 在工具中预览、上传体验版并提交审核。
