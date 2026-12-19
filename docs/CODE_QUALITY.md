# 微信开发者工具代码质量修复（2026-12-19）

## 问题

开发者工具「代码质量」显示三项未通过：

1. JS 文件未压缩：`project.config.json` 中 `setting.minified` 为 `false`。
2. 未启用组件按需注入：`app.json` 缺少 `lazyCodeLoading`。
3. 图片和音频资源总大小超过 200K：文档、证据截图、预览图和小程序代码都在项目根目录；另外两张客服二维码图片各约 126K。

## 修复

- `project.config.json`：`setting.minified = true`、`lazyCodeLoading` 由 `app.json` 配置。
- `miniprogram/app.json`：新增 `"lazyCodeLoading": "requiredComponents"`。
- 小程序源码整体移入 `miniprogram/`，`project.config.json` 的 `miniprogramRoot` 改为 `miniprogram/`。
  - `docs/`、`evidence/`、`server/`、预览图等不再属于小程序根目录。
  - 解决代码质量统计把文档/历史截图计入图片资源、同时减小正式代码包。
- 压缩`miniprogram/assets/service-wechat-poster.jpg`、`service-wechat-qr.jpg` 为 460×680 JPEG（每张 64.1 KiB）；QR 解码验证仍可识别。
- 小程序目录图片总量：约 **168.8 KiB**（上限 200 KiB）。
- 删除预览二维码临时文件，避免被扫描为项目资源。

## 验证方式

用微信开发者工具打开仓库根目录，进入「代码质量」点击「重新扫描」。后端和线上数据不受这次前端工程结构变更影响。
