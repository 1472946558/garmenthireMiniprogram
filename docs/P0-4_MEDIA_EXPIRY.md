# P0-4 发布媒体与有效期记录

> 状态：图片/视频/本地存储、富文本、30 天有效期、我的发布/重新发布完成；OSS/COS 与微信媒体内容安全接口待外部配置。
>
> 关联：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`P0-3_PIN_PAYMENT.md`](P0-3_PIN_PAYMENT.md)、[`DATA_MODEL.md`](DATA_MODEL.md)

## 1. 目标

- 发布支持最多 6 张图片、1 个 ≤60 秒视频。
- 支持纯文本/富文本；富文本后端安全过滤。
- 信息发布后 30 天有效，到期下架。
- 置顶有效期覆盖信息有效期。
- 我的发布可查看状态、有效期、置顶到期，过期可重新发布。

## 2. 数据库

H2/production `V7__post_media_expiry.sql`：

- `posts.images_json`
- `posts.video_url`
- `posts.content_format`（PLAIN/RICH）
- `posts.expire_at`
- `post_revisions.video_url`
- `post_revisions.content_format`

存量数据回填 `expire_at = 发布时间 + 30 天`。

## 3. 发布

### 3.1 图片

- 最多 6 张，JPG/PNG/WebP，单张 ≤5MB。
- 前端 `wx.chooseMedia` 选择，`wx.uploadFile` 上传。
- 后端 `/api/v1/uploads` 校验登录、类型、大小，保存到 `app.upload-dir`。
- 返回 `/uploads/{uuid}.{ext}`；前端转换为绝对地址保存。
- 发布时 `imagesJson` 传 JSON 数组，后端最多 6 个、只接受本地/HTTP(S) 地址。

### 3.2 视频

- 最多 1 个，MP4/MOV，≤60 秒，≤100MB。
- 前端 `wx.chooseMedia` 校验时长/大小后上传。
- 后端校验 MIME、扩展名、大小。
- 详情页 `video` 组件播放。

### 3.3 富文本

- 发布页支持纯文本/富文本切换。
- 富文本使用微信 `editor`，支持加粗、斜体、下划线。
- 后端 `RichTextSanitizer` 基于 jsoup 白名单过滤：
  - 允许 `p/br/strong/b/em/i/u/ul/ol/li/blockquote`。
  - 移除 script、iframe、事件属性、外链等。
- 详情页用 `rich-text` 渲染；列表使用后端 `contentText` 纯文本摘要。
- 富文本编辑器的完整工具栏/图片内嵌/粘贴清洗后续增强。

### 3.4 上传存储

- 当前为本地磁盘 `app.upload-dir`（Docker `/app/uploads`，命名卷持久化）。
- 访问路径 `/uploads/**`，生产环境 GET 公开。
- 正式商用建议切 OSS/COS + CDN；本地存储不适合多实例/大流量。
- 图片/视频内容安全接口（`mediaCheckAsync`）待接入；当前仅 MIME/大小校验 + 人工审核。

## 4. 有效期

- 新建/审核通过：`expire_at = 当前时间 + 30 天`。
- 购买置顶：`expire_at = max(原有效期, 置顶到期)`。
- `PostFeedService` 只返回 `expire_at IS NULL OR expire_at > 当前时间` 的已发布信息。
- `PostExpiryScheduler` 定时把 `PUBLISHED` 且过期的信息置为 `EXPIRED`。
- 我的发布显示有效期；过期信息可重新发布：
  - `POST /api/v1/posts/{id}/renew`
  - 复制最新内容/图片/视频/格式为新 revision，状态 `PENDING`，重新审核。
  - 审核通过后重新获得 30 天有效期。
- 已发布/已过期信息不能直接绕过审核恢复。

## 5. 我的发布

页面：`pages/my-posts/index`

- 状态：待审核/已发布/已驳回/已下架/已过期/申诉中。
- 显示分类、站点、有效期、置顶到期。
- 操作：查看、置顶/续费、过期重新发布。
- 个人中心“我的发布”入口已接入。

## 6. 媒体与详情

- 详情页展示图片、视频、有效期、富文本。
- 列表使用 `contentText` 纯文本摘要，避免显示 HTML。
- 动态 feed 过滤过期信息。

## 7. 验证

### 7.1 自动化

`mvn -o clean test`：

- MediaExpiryTest：3/3
- PinFlowTest：4/4
- AdminFlowTest：6/6
- AuthFlowTest：8/8
- ContentSafetyServiceTest：4/4
- Fix01FoundationTest：7/7
- Fix01ProductionContractTest：3/3
- ProductionSecurityTest：1/1
- 合计 36 项通过，0 失败

覆盖：

- 图片上传成功，公开 URL 可访问。
- 发布带图片信息，`expire_at` 约 30 天。
- 审核通过后详情返回 `images`、`expireAt`。
- 富文本 script 被过滤，`contentText` 返回纯文本。
- 过期信息被 scheduler 置为 `EXPIRED`，公开详情 404。
- 我的发布显示 EXPIRED，重新发布后 PENDING，审核通过后重新公开。

### 7.2 MySQL/Docker

- MySQL dev Flyway v6 → v7 成功。
- 实测上传 PNG → `/uploads/...` 返回 200 image/png。
- 发布带图片信息 → 审核通过 → 公开详情 `images` 与 `expireAt` 正确。
- MySQL 计算有效期 30 天。
- 测试数据与测试文件已清理。
- Docker `backend-dev` 已挂载 `garment_uploads` 命名卷。

### 7.3 前端检查

- TypeScript `tsc --noEmit` 通过。
- 发布/详情/首页/我的发布/订单/置顶页 WXML/WXSS 通过 `wcc`/`wcsc` 编译。
- 微信开发者工具视觉/点击/视频播放验收待人工执行。

## 8. 未完成

- OSS/COS/CDN 正式存储。
- 微信 `mediaCheckAsync` 图片/视频内容安全。
- 富文本完整工具栏、粘贴清洗、图片内嵌。
- 视频封面、压缩、转码、时长服务端校验。
- 过期提醒（站内/客服）、批量重新发布。
- 真实微信支付仍未接入；不影响本节点媒体/有效期。

## 9. 下一步（P0-5）

1. 认证体系：实名/企业/工厂、标签、审核。
2. 客服海报图、加群引导。
3. 区域选择器选中态、测试站隐藏、分类顺序三处 UI 收尾。
4. 首页橙色营销条样式统一。
5. 正式环境 OSS/内容安全/微信支付接入。
