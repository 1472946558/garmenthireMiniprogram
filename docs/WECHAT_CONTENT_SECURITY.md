# 微信内容安全接入（msgSecCheck / mediaCheckAsync）

> 日期：2026-12-11
>
> 状态：`TEXT_ENABLED / MEDIA_CALLBACK_READY`，等待微信后台配置消息推送。

## 1. 已接入

- 文本：`msgSecCheck` v2，发布前同步检测标题+正文
- 图片：`mediaCheckAsync` v2，发布后异步提交，最多 6 张
- 视频：微信异步接口不覆盖视频，继续人工审核
- 本地敏感词：保留，作为第一道预检
- 机器结果写库：`posts.security_status`、`post_security_checks`
- 管理员待审核详情显示“机器审核”状态
- `security_status=RISKY` 的信息禁止管理员通过审核
- 异步回调判为 RISKY 时：待审核信息置为 REJECTED，已发布信息置为 OFFLINE

## 2. 状态含义

| 状态 | 含义 |
|---|---|
| PASS | 机器通过，仍需人工审核 |
| REVIEW | 机器建议人工复核 |
| RISKY | 机器判定风险，不能审核通过 |
| PENDING | 图片检测中，等待回调 |
| ERROR | 微信接口调用失败，转人工 |
| MANUAL | 未启用/仅人工 |
| DISABLED | 内容安全未启用 |
| UNKNOWN | 历史数据未检测 |

## 3. 微信后台配置

### 3.1 IP 白名单

微信公众平台 → 开发管理 → 开发设置 → IP 白名单，加入服务器公网 IP：

```text
8.138.181.206
```

生产服务器已实测可调用 `msgSecCheck`。

### 3.2 消息推送

微信公众平台 → 开发管理 → 开发设置 → 消息推送：

```text
URL：https://api.yyfzq.cn/api/v1/wechat/media-check-callback
Token：见服务器 deploy/env.prod 的 WECHAT_MSG_TOKEN
数据格式：JSON
加密方式：明文模式
```

Token 必须和服务器 `deploy/env.prod` 里的 `WECHAT_MSG_TOKEN` 一致。  
保存时微信会发 GET 验证请求，后端 `/api/v1/wechat/media-check-callback` 已支持返回 `echostr`。

### 3.3 回调行为

- 微信最多 30 分钟内推送图片检测结果
- 后端按 `trace_id` 更新 `post_security_checks`
- 同一 `trace_id` 重复回调幂等更新
- 风险图片会让信息不发布/下架
- 回调验证失败返回 403

## 4. 服务器配置

`deploy/env.prod`：

```text
PUBLIC_BASE_URL=https://api.yyfzq.cn
WECHAT_CONTENT_SECURITY_ENABLED=true
WECHAT_MSG_TOKEN=与微信后台一致的Token
```

`PUBLIC_BASE_URL` 用于把 `/uploads/xxx` 拼成微信可访问的完整图片 URL。

## 5. 审核流程

```text
提交
  → 本地敏感词
  → msgSecCheck 文本
      risky → 直接拒绝（不入库）
      review/pass → 入库 PENDING
  → 图片 mediaCheckAsync
      返回 trace_id → 图片状态 PENDING
  → 微信回调
      pass/review/risky → 更新机器状态
  → 管理员人工审核
      RISKY 禁止通过
      PENDING 可等待，也可人工判断
  → 发布
```

## 6. 验证

- 服务器直接调用 `msgSecCheck`：返回 `errcode=0`、`suggest=pass`
- 回调 GET 验证：`echostr` 正确返回
- H2/生产：Flyway V12 已应用
- 全量测试：43 项通过
- 生产部署：`https://api.yyfzq.cn` 健康检查 200

## 7. 说明

- 微信官方接口异常时不会自动放行，保持 ERROR/PENDING 转人工
- 视频仍需人工审核
- 图片检测结果异步，最多 30 分钟；未配置消息推送时图片会停在 PENDING
- 不建议关闭 `WECHAT_CONTENT_SECURITY_ENABLED`
