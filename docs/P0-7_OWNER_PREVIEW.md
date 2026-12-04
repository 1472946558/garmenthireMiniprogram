# P0-7 “我的发布”查看 404 修复记录

> 日期：2026-12-05
>
> 状态：`CODE_COMPLETE / TESTS_PASS`
>
> 关联：[`P0-4_MEDIA_EXPIRY.md`](P0-4_MEDIA_EXPIRY.md)、[`P0-2_REVIEW_ADMIN.md`](P0-2_REVIEW_ADMIN.md)

## 1. 现象

真机“我的发布”中，一条 `PENDING` 信息显示“待审核”，卡片只有“查看”按钮：

![我的发布-待审核](../evidence/P0-7/my-posts-pending.jpg)

点击“查看”后无法打开详情。

## 2. 定位

`GET /api/v1/posts/{id}` 只查询：

```sql
WHERE p.id=?
  AND p.status='PUBLISHED'
  AND p.published_at IS NOT NULL
  AND (p.expire_at IS NULL OR p.expire_at > CURRENT_TIMESTAMP)
```

但 `GET /api/v1/me/posts` 会返回全部状态（PENDING/REJECTED/OFFLINE/EXPIRED）。
因此“我的发布”对非 PUBLISHED 信息显示“查看”，点进去必然 404。

同类问题：

- 待审核 PENDING
- 已驳回 REJECTED
- 已下架 OFFLINE
- 已过期 EXPIRED

这四种状态都受影响，不只是截图中的待审核。

## 3. 修复

### 3.1 后端

- 详情查询改为“公开可见 或 本人可见”：

```sql
WHERE p.id=?
  AND s.enabled=TRUE AND c.enabled=TRUE
  AND (
    (p.status='PUBLISHED' AND p.published_at IS NOT NULL
      AND (p.expire_at IS NULL OR p.expire_at > CURRENT_TIMESTAMP))
    OR p.user_id=?
  )
```

- `PostSummary` 增加 `status` 字段，返回真实状态。
- 匿名用户对非公开信息仍然 404，不泄露内容。
- 本人可查看自己的 PENDING/REJECTED/OFFLINE/EXPIRED 信息。
- 新增 `OwnerPreviewTest` 覆盖：
  - 本人查看待审核 200，公开 404
  - 审核通过后公开 200
  - 本人查看已驳回 200，公开 404
  - 本人查看已下架 200，公开 404
  - 本人查看已过期 200，公开 404

### 3.2 前端

- 详情页本人查看非 PUBLISHED 信息时显示状态提示：
  - 待审核 · 仅自己可见
  - 已驳回 · 仅自己可见
  - 已过期 · 仅自己可见
  - 已下架 · 仅自己可见
- 预览状态隐藏收藏/举报/分享/置顶等公开操作。
- 待审核信息右上角时间使用创建时间，避免空白。
- 置顶入口只对 PUBLISHED 开放。
- “我的发布”卡片增加正文摘要，避免标题为“1”时无法辨认内容。
- 我的发布接口增加 `contentText`，富文本也会转纯文本摘要。

## 4. 排查中排除的问题

- MySQL CLI 查询中文显示 `???`，但 `HEX()` 为 UTF-8：
  - `中文测试标题` = `E4B8AD...`
  - `张三` = `E5BCA0E4B889`
  - 小程序端也正确显示“招工·康乐”。
- 原因是 MySQL CLI 会话 `character_set_client=latin1`；不是数据损坏。
- 截图里的标题 `1`、正文 `1` 是测试数据，不是标题绑定错误。
- 真实发布信息中文存储在数据库和应用端均正常。

## 5. 验证

- `mvn -o clean test`：41 项通过，0 失败。
  - OwnerPreviewTest 3/3
  - 其余 38 项不回归
- MySQL/Docker 实测（真实用户 14339）：
  - 本人 `GET /posts/14339` → 200，status=PENDING，content/电话可读。
  - 匿名 `GET /posts/14339` → 404。
  - `GET /me/posts` → contentText 正常。
- 前端 `tsc --noEmit`、详情/我的发布 WXML/WXSS 编译通过。

## 6. 后续

- 已驳回信息目前可查看，但还没有“编辑后重新提交”入口；当前提示为查看/重新发布。
- 如需要，可补：
  - 驳回原因展示
  - 编辑并重新提交
  - 下架/删除本人信息
  - 我的发布分页
