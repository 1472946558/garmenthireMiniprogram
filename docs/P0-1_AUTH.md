# P0-1 登录与身份改造记录

> 状态：代码完成，等待真实微信 AppID/Secret 与开发者工具真机验收。
>
> 关联：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`DATA_MODEL.md`](DATA_MODEL.md)

## 1. 目标

- 用户通过微信 `wx.login` 登录，服务端换取 openid 并签发 JWT。
- 支持微信手机号授权绑定。
- 发布、收藏、举报、钱包、置顶订单都绑定登录用户，移除 `userId=1`。
- 未登录用户浏览公开信息时电话脱敏；登录后完整展示。
- 为后续审核后台、订单、认证提供可信身份。

## 2. 后端改动

### 2.1 新增认证模块 `com.garment.recruit.auth`

| 文件 | 作用 |
|---|---|
| `AuthController` | `POST /api/v1/auth/login`、`POST /api/v1/auth/phone`、`GET /api/v1/me`、`POST /api/v1/auth/logout` |
| `AuthService` | 查找/创建用户、签发 token、绑定手机号 |
| `WechatAuthClient` | `jscode2session`、`access_token`、`getuserphonenumber`；dev 环境无凭证时使用测试身份 |
| `JwtService` | HMAC-SHA256 JWT 签发与校验，默认 7 天 |
| `JwtAuthenticationFilter` | 解析 `Authorization: Bearer`，写入 SecurityContext |
| `AuthContext` | 控制器读取当前用户，未登录抛 401 |
| `AuthException` / `ApiExceptionHandler` | 统一 JSON 错误响应 |

### 2.2 用户表字段

H2 `V2__feed_business.sql` 与生产 `V5__auth_identity.sql` 增加：

- `unionid`
- `phone`
- `avatar_url`
- `last_login_at`
- `updated_at`

H2 `users.id` 改为自增 identity，并从 2 开始，保留 `dev-user` id=1。

### 2.3 身份归属

| 接口 | 改动 |
|---|---|
| `POST /api/v1/posts` | 发布人只从 JWT 读取，忽略客户端 `userId`；测试中传入 999 仍写入真实登录用户 |
| `POST/DELETE /api/v1/favorites` | 使用当前登录用户 |
| `POST /api/v1/reports` | 使用当前登录用户 |
| `GET /api/v1/me` | 返回当前用户 |
| `GET /api/v1/wallet`、`/wallet/orders`、`/wallet/recharge-orders` | 使用当前登录用户 |
| `POST /api/v1/orders/pin` | 使用当前登录用户，并校验信息归属 |

### 2.4 电话展示

- `PostFeedService` 对未登录请求返回 `139****2001`。
- 登录请求返回完整 `13900002001`。
- 前端未登录点“拨打电话”先引导登录；登录后刷新列表/详情再拨号。

### 2.5 安全配置

- dev/docker-dev：保留放行，但 JWT 过滤器仍解析登录态；写接口由控制器强制 `AuthContext.requireUserId()`。
- prod：
  - 公开：登录、分类、站点、信息列表/详情、公共配置、置顶配置、钱包套餐。
  - 需登录：发布、收藏、举报、钱包、订单、`/me`。
  - 管理接口：`ROLE_ADMIN`，P0-2 再接管理员登录。
- 支付通知仍未认证放行，保持原有生产安全测试的拒绝行为。

## 3. 前端改动

| 文件 | 改动 |
|---|---|
| `pages/login/index` | 新增登录页：协议勾选、微信一键登录、手机号授权、稍后绑定 |
| `services/session.ts` | token/user 存储、登录态判断、`ensureLogin()` |
| `services/api.ts` | 自动带 `Authorization`；401 清理登录态；新增 auth 接口；移除 `userId` 默认值 |
| `app.ts` | globalData 增加 token/user，启动读取本地登录态 |
| `pages/profile/index` | 登录/未登录状态、手机号、退出登录、金币/发布/订单/认证入口 |
| `pages/home/index` | 发布、收藏、举报、拨号前登录；登录后刷新 feed |
| `pages/detail/index` | 拨号、收藏、举报前登录；登录后刷新详情 |
| `pages/publish/index` | 提交前登录；移除 `userId: 1` |
| `pages/wallet/index` | 未登录引导登录；移除 `userId` 参数 |
| `pages/list/index` | 移除 `userId: 1` |
| `app.json` | 注册 `pages/login/index` |

## 4. 配置

```text
WECHAT_APP_ID=...
WECHAT_APP_SECRET=...
JWT_SECRET=...            # 生产必须配置；未配置时启动生成随机密钥并告警
JWT_TTL_SECONDS=604800    # 可选，默认 7 天
```

- `.env.example` 已加入 `JWT_SECRET`。
- `compose.yaml` 的 `backend-dev` 已传 `JWT_SECRET`，默认 `dev-only-change-me`。
- 真实 AppID/Secret 存在 `.env.local`，但本机测试没有调用真实微信接口。

## 5. 验证

### 5.1 自动化测试

命令：

```bash
cd server
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home \
  mvn -q clean test
```

结果：

- `AuthFlowTest`：8/8 通过
- `Fix01FoundationTest`：7/7 通过
- `Fix01ProductionContractTest`：3/3 通过
- `ProductionSecurityTest`：1/1 通过
- `MySql84FoundationIT`：仍需 Docker socket，本轮跳过
- 合计 19 项通过，0 失败

### 5.2 本机接口冒烟

- `POST /auth/login`（code=`dev:smoke-user`）：返回 token，用户 id=2，`needPhone=true`
- `GET /posts/2001` 未登录：`139****2001`
- `GET /posts/2001` 登录：`13900002001`
- `GET /me`：当前用户 openid `smoke-user`
- `POST /auth/phone`：开发环境绑定 `13800138000`
- `GET /wallet`：返回当前用户 id=2
- `POST /posts` 传伪造 `userId=999`：创建成功，归属登录用户（自动化测试已断言数据库 user_id）

### 5.3 MySQL/Docker 验证

- `docker compose --env-file .env.example up -d --build backend-dev` 重建成功。
- MySQL 8.4 dev 库 Flyway 从 v4 升到 v5，`users` 新增 `unionid/phone/avatar_url/last_login_at/updated_at`。
- Docker dev 实测：登录返回用户 id=12；公开详情 `138****1000`，登录后 `13800001000`；`/me` 正常；发布传伪造 `userId=999`，数据库实际 owner 为登录用户 12。
- 测试数据已清理。

### 5.4 前端检查

- 使用临时 TypeScript 声明对 `app.ts`、`services`、`pages` 做 `tsc --noEmit` 检查，通过。
- 微信开发者工具视觉/点击验收：待执行（此前存在黑色渲染层问题）。

## 6. 未完成/外部依赖

- 真实 `wx.login` 换 openid：需要开发者工具/真机产生有效 code，且后端配置 AppID/Secret；本机未调用真实微信接口。
- 真实微信手机号授权：需要真机用户点击授权；当前 dev 回退返回固定测试号码。
- 正式 JWT 密钥：生产环境必须配置 `JWT_SECRET`，不能使用 dev 默认值。
- 管理员登录与 `ROLE_ADMIN`：P0-2 实现。
- 登录页视觉、键盘、协议页：需要开发者工具/真机人工验收。
- 历史 `userId=1` 数据仍在开发库中，生产迁移不写入测试用户。

## 7. 下一步（P0-2）

1. 管理员登录（2 个账号）与 `ROLE_ADMIN`。
2. 审核后台：待审列表、通过/驳回、驳回理由、申诉、抽查。
3. 内容安全：敏感词、微信内容安全接口、重复发布。
4. 审计日志与客户抽查记录。
