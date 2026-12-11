# 六类信息商用增删改查（CRUD）

> 日期：2026-12-11
>
> 状态：后端完成，后台内容管理完成，用户端编辑/删除完成。

## 1. 六类业务

六类共用同一套信息模型，通过 `categoryId` 和 `extraData` 区分：

- 招工 `RECRUIT`
- 裁片外发 `OUTSOURCE`
- 寻找货源 `SOURCE`
- 出租/转让 `RENT_TRANSFER`
- 简历库 `RESUME`
- 商业推广 `PROMOTION`

不需要为每一类复制六套接口；前端六个表单调用同一组真实接口，字段写入 `extraData`。

## 2. 用户端接口

| 操作 | 接口 |
|---|---|
| 新增 | `POST /api/v1/posts` |
| 公开列表 | `GET /api/v1/posts` |
| 详情/本人预览 | `GET /api/v1/posts/{id}` |
| 我的发布 | `GET /api/v1/me/posts` |
| 编辑 | `PUT /api/v1/posts/{id}` |
| 删除 | `DELETE /api/v1/posts/{id}` |
| 过期重新发布 | `POST /api/v1/posts/{id}/renew` |

规则：

- 只能编辑/删除本人信息
- 编辑后状态回到 `PENDING`，重新审核
- 无图、文本 PASS、符合低风险条件时可自动重新发布
- 删除是软删除 `DELETED`，首页和我的发布不再展示
- 已发布信息编辑会先下首页，避免未审核内容继续展示

## 3. 前台页面

- `pages/publish/index` 支持新增和编辑（`?id=`）
- 六个分类表单共用
- 我的发布增加“编辑/删除”
- 编辑会回填标题、正文、联系人、电话、地址、图片、视频和分类字段
- 发布成功区分“自动发布/提交审核”

## 4. 管理后台发布

后台新增“内容管理”：

- 新增发布
- 编辑任意信息
- 删除信息
- 查看已发布内容
- 管理员发布直接 `PUBLISHED`，`security_status=ADMIN`
- 管理员发布归属平台账号（`__platform_admin__`）
- 管理员发布写审计日志

后台管理接口：

| 操作 | 接口 |
|---|---|
| 列表 | `GET /api/v1/admin/posts` |
| 详情 | `GET /api/v1/admin/posts/{id}` |
| 新增 | `POST /api/v1/admin/posts` |
| 编辑 | `PUT /api/v1/admin/posts/{id}` |
| 删除 | `DELETE /api/v1/admin/posts/{id}` |

## 5. 必填规则

- 所有类型：联系电话
- 招工、出租/转让、商业推广：联系人/商家名称 + 详细地址
- 标题、正文、分类、站点
- 图片最多 6 张，视频最多 1 个

前后端都校验。

## 6. 状态

| 状态 | 含义 |
|---|---|
| PENDING | 待审核 |
| PUBLISHED | 已发布 |
| REJECTED | 已驳回 |
| OFFLINE | 已下架 |
| EXPIRED | 已过期 |
| DELETED | 已删除（软删除） |
| APPEALING | 申诉中 |

## 7. 验证

- `PostCrudTest`：用户新增/编辑/删除、管理员新增/编辑/删除
- 全量测试 **45 项通过**
- 生产后台内容管理页面已用无头 Chrome 打开验证
- 生产管理员 CRUD 接口已实测
- 前台 TypeScript/WXML 编译通过

## 8. 限制

- 管理后台图片目前填 URL，后续可加后台直接上传
- 用户编辑富文本时编辑器回填有限，复杂富文本建议重新编辑
- 删除是软删除，数据库保留审计；如要物理删除需管理员另行操作
- 管理员发布默认直接发布，不做人工二次审核；审计日志保留
