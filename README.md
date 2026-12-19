# 衣衣服装圈

项目由三部分组成：

- `miniprogram/`：微信原生小程序（TypeScript + WXML + WXSS）。微信开发者工具打开仓库根目录，`project.config.json` 通过 `miniprogramRoot` 指向该目录。
- `server/`：Java 21 / Spring Boot 后端，Flyway 迁移位于 `server/src/main/resources/db/migration`。
- `docs/`、`evidence/`：需求、部署、验收记录及历史截图，不参与小程序打包。

## 环境

- Node.js 20.19+ / 22.13+ / 24+（只用于小程序类型检查和 lint，不参与运行时）
- Maven + JDK 21
- 微信开发者工具

## 常用命令

```bash
# 小程序类型检查 + lint
npm install
npm run verify:miniprogram

# 后端测试（使用内嵌 H2，不依赖 Docker/MySQL）
mvn -f server/pom.xml test

# 本地 MySQL + 后端容器（需要 Docker）
./scripts/start-dev.sh

# 打开微信开发者工具
/Applications/wechatwebdevtools.app/Contents/MacOS/cli open --project "$PWD"
```

生产接口：`https://api.yyfzq.cn/api/v1`。

## 小程序发布

1. 用微信开发者工具打开仓库根目录。
2. 确认 `project.config.json` 中 `miniprogramRoot` 为 `miniprogram/`。
3. 在工具中预览、上传体验版并提交审核。

## 代码约定

- 分类顺序和分类行为开关统一放在 `miniprogram/config/category.ts`。
- 客服电话、微信号和二维码默认图统一放在 `miniprogram/config/service.ts`。
- 发布状态变更统一通过后端 `PostPublicationService`；有效期规则统一通过 `PostValidityPolicy`。
- 新增数据库变更必须同时提供 `production` 与 `h2` 两份迁移，并补对应服务端测试。
- 推送和 PR 会运行 `.github/workflows/ci.yml`：小程序类型检查/lint + 后端测试。
- 更完整的结构说明见 [ARCHITECTURE.md](docs/ARCHITECTURE.md)。
