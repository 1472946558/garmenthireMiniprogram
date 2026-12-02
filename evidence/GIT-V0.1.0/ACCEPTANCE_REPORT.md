# GIT-V0.1.0 版本提交证据

## 范围

将当前制衣招工小程序源码、Java 后端、Flyway 迁移、接口文档、测试脚本和验收文档提交到：

`https://github.com/1472946558/garmenthireMiniprogram`

## 排除内容

- `project.private.config.json`：微信开发者工具本机配置。
- `server/target/`：Java 编译产物。
- `contract_final_v3.docx`：客户合同源文件，不属于代码版本。
- 环境密钥、Token、证书和 `.env` 文件。

## 版本验证

- 分支：`main`
- 标签：`v0.1.0`
- 详细提交哈希以 GitHub 远端记录为准。

## 自动验证

- Java 21 Maven 构建：PASS
- H2 Flyway V1/V2/V3 启动：PASS
- `scripts/acceptance-t01.sh`：PASS，5 项检查
- 远端推送：待本次提交完成后更新
