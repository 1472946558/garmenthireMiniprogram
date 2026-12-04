# T02-A API 证据

- 页面调用：`POST /api/v1/posts`
- 公共字段：`siteId`、`categoryId`、`title`、`content`、`addressText`、`contactName`、`contactPhone`
- 分类字段：`extraData`，包含 `schemaVersion=T02-A`、`categoryCode`、三级站点和业务字段
- 现有 `/api/v1/sites`、`/api/v1/sites/{id}/children`、`/api/v1/filter-dictionaries` 作为真实字段来源
- 正式 profile 写接口仍受认证保护；真实微信登录/JWT未完成，未伪造写入成功证据
