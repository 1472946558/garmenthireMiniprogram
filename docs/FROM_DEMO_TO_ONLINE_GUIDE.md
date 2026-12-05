# 从“能用”到“能上线”：小白版生产加固教程

> 适用项目：衣衣服装圈小程序  
> 目标：把认证材料、图片视频、内容安全、微信支付、HTTPS 部署做到可以正式商用。  
> 阅读方式：先看第 0、1 节，再按第 3 → 4 → 5 → 6 → 7 的顺序做。不要跳步。

---

## 0. 先记住三句话

1. **认证材料（身份证、营业执照、工厂照片）不能放在公开 `/uploads` 里。** 文件名是 UUID 也不等于安全。
2. **图片/视频可以放公开 COS/CDN；认证材料必须放私有桶，只能管理员临时访问。**
3. **微信支付不是“写个按钮”**，必须有商户号、API 证书、API v3 密钥、公网 HTTPS 回调，四样缺一不可。

你现在只差两件事：

- 生产加固（认证私有化/加密、OSS/COS、内容安全、HTTPS）
- 真实微信支付（等商户参数）

---

## 1. 当前系统现状

| 项目 | 现在 | 风险 |
|---|---|---|
| 认证材料 | 和帖子图片一样进 `/uploads/**`，公开可访问 | 身份证/营业执照泄露 |
| 证件字段 | `id_no`、`credit_code` 明文入库 | 数据库被拖库即泄露 |
| 图片/视频 | 本地磁盘 `uploads/`，Docker 命名卷 | 多实例无法共享、无 CDN、备份麻烦 |
| 内容安全 | 本地敏感词 + 人工审核 | 没有微信官方 `msgSecCheck`/`mediaCheckAsync` |
| 支付 | `WechatPaymentGateway` 占位；TEST 适配器 | 真实支付不可用 |
| 网络 | 局域网 HTTP `192.168.x.x:18085` | 真机能用，正式环境不能用 |
| 管理后台 | `/admin/` 静态页 | 需要 HTTPS、强密码、限制访问 |

代码位置：

- 上传：`server/src/main/java/com/garment/recruit/upload/`
- 认证：`server/src/main/java/com/garment/recruit/admin/CertificationService.java`
- 内容安全：`server/src/main/java/com/garment/recruit/post/ContentSafetyService.java`
- 支付：`server/src/main/java/com/garment/recruit/pin/WechatPaymentGateway.java`
- 前端认证页：`pages/certification/index`
- 前端置顶支付页：`pages/pin-purchase/index`

---

## 2. 目标架构

```text
微信小程序
   │ HTTPS
   ▼
Nginx / Caddy（api.example.com）
   │
   ▼
Spring Boot（Docker，内网 8080）
   ├── MySQL（云数据库，内网）
   ├── COS 公开桶（帖子图片/视频 + CDN）
   ├── COS 私有桶（认证材料，只允许后端/管理员）
   ├── 微信内容安全（msgSecCheck / mediaCheckAsync）
   └── 微信支付 v3（JSAPI + 回调）
```

原则：

- 小程序只访问 `https://api.example.com`，不直接访问数据库/本地磁盘。
- 帖子媒体走 CDN；认证材料不走 CDN、不生成永久公网 URL。
- 所有密钥只放服务器环境变量/密钥管理，不进 Git。

---

## 3. 今天就能做的“止血”（1–2 小时）

在接 COS 之前，先做这几件事，避免继续泄露：

### 3.1 停止上传真实证件到公开目录

在代码改成私有存储之前：

- 不要再用真实身份证/营业执照测试。
- 已上传的测试证件从 `/uploads` 删除。
- 生产环境不要开放 `/uploads/**` 给认证材料。

**需要我改的代码（我可以直接做）：**

- 认证上传走独立接口 `purpose=cert`，保存到私有目录/私有桶。
- 数据库只存 `object_key`，不存公开 URL。
- 管理员查看时走鉴权接口，生成 5 分钟临时 URL。
- 匿名访问返回 403/404，其他用户也不能看。

### 3.2 管理员账号

- 生产环境不要用 `admin/admin123`、`ops/ops123`。
- 设置强密码：
  - `ADMIN_USERNAME` / `ADMIN_PASSWORD`
  - `OPS_USERNAME` / `OPS_PASSWORD`
- 管理后台最好加一层 IP 白名单（只允许公司/你的固定 IP）。

### 3.3 数据库备份

- 云数据库开启每日自动备份，保留 7–30 天。
- 每周手动导出一次，存到另一个账号/对象存储。
- 一定要做一次“恢复演练”，否则备份等于没有。

### 3.4 全站 HTTPS

- 正式环境不能再用 `http://192.168.x.x:18085`。
- 域名 + 备案 + SSL 证书 + Nginx/Caddy，见第 7 节。
- 小程序后台把 `https://api.example.com` 加入 request 合法域名。

---

## 4. 认证材料私有存储 + 加密（最高优先级）

### 4.1 存储怎么分

推荐用腾讯云 COS（和微信生态更顺），也可以换成阿里云 OSS。建两个桶：

| 桶 | 权限 | 用途 | CDN |
|---|---|---|---|
| `garment-post-prod-<APPID>` | 公有读私有写 | 帖子图片/视频 | 开 |
| `garment-cert-prod-<APPID>` | 私有读写 | 身份证/营业执照/工厂照片 | **绝对不开** |

认证桶的目录：

```text
cert/{userId}/{yyyy}/{MM}/{uuid}.jpg
```

数据库只存：

```text
cos://garment-cert-prod/cert/24/2026/12/xxxx.jpg
```

不要存 `https://...` 永久公网地址。

### 4.2 腾讯云 COS 创建步骤（小白版）

1. 打开 `https://cloud.tencent.com`，注册并实名认证。
2. 搜索“对象存储 COS”，开通。
3. 创建存储桶：
   - 名称：`garment-cert-prod-<你的APPID>`
   - 地域：广州（和你服务器近）
   - 访问权限：**私有读写**
   - 不开 CDN、不开静态网站
4. 再建一个公开桶 `garment-post-prod-<APPID>`：
   - 访问权限：公有读私有写
   - 后面挂 CDN 域名
5. 创建子账号（CAM）：
   - 用户类型：编程访问
   - 只授予这两个桶的 `GetObject`、`PutObject`、`DeleteObject`、`HeadObject`
   - 不要给主账号密钥
6. 保存：
   - `COS_SECRET_ID`
   - `COS_SECRET_KEY`
   - `COS_REGION=ap-guangzhou`
   - `COS_POST_BUCKET`
   - `COS_CERT_BUCKET`
7. 私有桶开启服务端加密：
   - COS 控制台 → 桶 → 安全管理 → 服务端加密
   - 选 SSE-COS 或 KMS（推荐 KMS）
8. 私有桶不要绑定任何公网域名，不要开 CDN。

### 4.3 上传/访问流程

```text
小程序选图
  → 后端 /uploads?purpose=cert
  → 后端校验登录、类型、大小
  → 后端用 CAM 密钥上传到私有桶
  → 数据库存 object_key
  → 管理员打开认证详情
  → 后端校验 ADMIN JWT
  → 生成 5 分钟预签名 URL（或后端流式返回）
  → 管理员查看
```

关键点：

- 认证材料不经过公开 CDN。
- 用户提交后不需要再看到证件原图；前端显示“已上传”。
- 管理员查看要写审计日志：谁、什么时候、看了哪条认证。
- 预签名 URL 5 分钟过期，不落库、不写日志。

### 4.4 证件字段加密

不要把 `id_no`、`credit_code` 明文放数据库。

推荐做法：

1. 腾讯云 KMS 创建一个密钥（CMK）。
2. 后端封装 `CryptoService`：
   - 用 AES-256-GCM；
   - 每次随机 12 字节 IV；
   - 存 `version:keyId:iv:ciphertext:tag`；
   - 解密只在管理员详情/审核时发生；
   - 日志、异常、审计里禁止打印明文。
3. 数据库新增加密列：
   - `id_no_cipher`
   - `credit_code_cipher`
4. 迁移旧数据：
   - 读出明文 → 加密 → 写新列；
   - 校验条数；
   - 确认无误后再删旧列；
   - 迁移前先备份。
5. 密钥轮换：
   - KMS 生成新版本；
   - 新数据用新版本；
   - 旧数据后台慢慢重加密；
   - 不要直接删旧密钥。

> 小白可以先做到：私有桶 + SSE-KMS + 管理员鉴权。字段级 AES-GCM 是第二步，但对身份证号/信用代码建议一起做。

### 4.5 旧数据迁移

1. 导出所有 `user_certifications` 中带 `id_front_url`、`id_back_url`、`license_url`、`factory_photos_json` 的记录。
2. 下载旧 `/uploads` 文件。
3. 上传到私有桶，得到新 object_key。
4. 更新数据库为新 key。
5. 校验文件能打开、管理员能看。
6. 删除旧公开文件，确认旧 URL 404。
7. 全量搜日志/数据库，确认没有残留公开 URL。

### 4.6 验收标准

- 未登录访问认证材料 URL：403/404。
- 其他普通用户访问：403/404。
- 管理员登录后可看，URL 5 分钟后失效。
- 数据库里没有明文身份证号/信用代码。
- 审计日志有查看记录。
- 私有桶没有绑定 CDN/公网域名。

---

## 5. 帖子图片/视频上 COS

### 5.1 建桶和 CDN

1. 用第 4.2 节的公开桶。
2. COS → 域名管理 → 添加 CDN 域名：
   - `media.example.com`
   - 源站选公开桶
   - 开启 HTTPS（免费证书或上传证书）
   - 按提示配置 CNAME
3. 小程序后台 → 开发管理 → 开发设置 → 服务器域名：
   - `request`：`https://api.example.com`
   - `uploadFile`：`https://api.example.com`（如果后端代传）
   - `downloadFile`：`https://media.example.com`（视频）
4. 图片 `<image>` 一般不受 request 域名限制，但视频/下载要配 downloadFile。

### 5.2 后端改造

现在 `LocalFileStorage` 写本地磁盘。改成：

```java
interface StorageService {
  StoredObject put(String purpose, MultipartFile file, long userId);
  String publicUrl(String key);
  String presignedUrl(String key, Duration ttl);
  void delete(String key);
}
```

- `LocalStorageService`：开发环境继续用。
- `CosStorageService`：生产用。
- `UploadController` 按 `purpose` 分流：
  - `post` → 公开桶
  - `cert` → 私有桶
- 环境变量：
  - `STORAGE_MODE=cos`
  - `COS_SECRET_ID` / `COS_SECRET_KEY`
  - `COS_REGION`
  - `COS_POST_BUCKET` / `COS_CERT_BUCKET`
  - `COS_POST_DOMAIN=https://media.example.com`

### 5.3 迁移

- 把现有 `uploads/` 文件批量上传到公开桶。
- 数据库里的 `/uploads/xxx` 改成 `https://media.example.com/xxx`。
- 保留旧文件 7 天，确认无 404 后删除。
- 视频较大，后端代传 100MB 可能慢；后续可改前端直传 STS，但第一版后端代传最简单。

---

## 6. 微信内容安全

### 6.1 要接哪两个接口

| 接口 | 用途 | 同步/异步 |
|---|---|---|
| `POST /wxa/msg_sec_check` | 标题、正文、评论等文本 | 同步 |
| `POST /wxa/media_check_async` | 图片/音频 | 异步，回调拿结果 |

视频：微信 `mediaCheckAsync` 主要覆盖图片/音频，**视频不能只靠这个接口**。建议：

- 腾讯云点播内容审核，或
- 视频抽帧 → 图片审核，或
- 人工审核 + 敏感词/画面抽检。

### 6.2 小程序后台配置

1. 登录 `https://mp.weixin.qq.com`。
2. 开发管理 → 开发设置 → 服务器域名：
   - request 合法域名：`https://api.example.com`
3. 开发管理 → 开发设置 → 消息推送：
   - URL：`https://api.example.com/api/v1/wechat/media-check-callback`
   - Token / EncodingAESKey 按页面生成
4. 开发管理 → 开发设置 → IP 白名单：
   - 填生产服务器公网 IP
   - 否则 access_token 获取会失败
5. 设置 → 服务内容声明 → 用户隐私保护指引：
   - 声明收集手机号、身份证、营业执照、图片
   - 小程序启动时按微信要求弹隐私授权

### 6.3 后端流程

```text
用户提交
  → 本地敏感词预检（已有）
  → msgSecCheck 文本
      pass → 继续
      review/risky → 拒绝/转人工
  → 图片 mediaCheckAsync
      返回 trace_id → 保存
      状态保持 PENDING
  → 微信回调
      pass → 机器通过（仍需人工审核）
      review/risky → 标记风险，人工处理
  → 管理员最终审核
  → 发布
```

数据库建议加：

```sql
security_provider VARCHAR(32)      -- WECHAT / LOCAL
security_text_status VARCHAR(24)   -- PASS/REVIEW/RISKY/ERROR
security_media_status VARCHAR(24)
security_trace_id VARCHAR(64)
security_checked_at DATETIME
security_detail JSON
```

规则：

- 任何接口超时/异常 → 保持 PENDING，转人工，**不要自动放行**。
- 结果写审计，管理员后台能看到“机器未通过/需人工”。
- `openid` 必传；`scene` 用论坛/社交日志场景（按微信文档选）。
- access_token 复用 `WechatAuthClient` 的缓存；不要每次重新取。

### 6.4 验收

- 正常文本：机器 pass，进入人工。
- 敏感文本：risky，拒绝/不下发。
- 违规图片：异步回调 risky，信息不发布。
- 接口超时：仍 PENDING，人工可审。
- 回调重复：幂等，不重复处理。

---

## 7. 真实微信支付

> **2026-12-05 商业决策**：客户确认首期免费，支付/置顶收费后置。当前 `MONETIZATION_ENABLED=false`，前端已隐藏付费入口；本节作为以后开通时的操作手册保留。

### 7.1 先办商户号

1. 打开 `https://pay.weixin.qq.com`。
2. 注册商户号（需要营业执照、法人身份证、银行账户）。
3. 产品中心 → JSAPI 支付 → 开通。
4. 产品中心 → AppID 账号管理 → 关联小程序 AppID `wx2b9bf1886c514bb0`。
5. 账户中心 → API 安全：
   - 申请 API 证书（下载证书工具）
   - 得到 `apiclient_key.pem`、证书序列号
   - 设置 API v3 密钥（32 位）
6. 准备公网 HTTPS 回调地址：
   - `https://api.example.com/api/v1/payment/notify`
   - 不能是 `127.0.0.1`、不能是局域网 IP。

### 7.2 参数表

写入服务器 `.env` 或密钥管理，不要发群里、不要提交 Git：

```text
WECHAT_MCH_ID=商户号
WECHAT_MCH_SERIAL_NO=API证书序列号
WECHAT_MCH_PRIVATE_KEY_PATH=/opt/secrets/apiclient_key.pem
WECHAT_API_V3_KEY=32位APIv3密钥
WECHAT_PAY_NOTIFY_URL=https://api.example.com/api/v1/payment/notify
WECHAT_PAY_PLATFORM_CERT_PATH=/opt/secrets/wechatpay_platform_cert.pem
WECHAT_APP_ID=wx2b9bf1886c514bb0
```

### 7.3 代码要补什么

现在 `WechatPaymentGateway` 只是占位：

```java
return new PaymentResult("WECHAT", "WECHAT_PREPAY_REQUIRED");
```

要改成：

1. 调 `POST https://api.mch.weixin.qq.com/v3/pay/transactions/jsapi`
2. 用商户私钥做 SHA256-RSA2048 签名
3. 拿 `prepay_id`
4. 生成小程序 `wx.requestPayment` 参数：
   - `timeStamp`
   - `nonceStr`
   - `package=prepay_id=xxx`
   - `signType=RSA`
   - `paySign`
5. 前端调 `wx.requestPayment`
6. 回调：
   - 验证微信支付签名
   - API v3 密钥解密
   - 校验金额、订单号、商户号
   - 幂等开通置顶权益
7. 主动查单 + 退款 + 对账

### 7.4 测试

- 先用 10 元真实订单。
- 支付成功 → 订单 PAID、置顶生效、展示时间更新。
- 取消支付 → 订单不生效。
- 重复回调 → 权益不重复加。
- 退款 → 权益按规则处理。
- 正式环境禁用 `TEST_SUCCESS`。

> 支付代码改造 + 联调，参数齐全后预计 1–2 天。没有商户参数无法“模拟真实支付”。

---

## 8. 服务器、域名、HTTPS

### 8.1 买什么

- 域名：`example.com`（阿里云/腾讯云）
- 备案：中国大陆服务器必须 ICP 备案
- 服务器：2 核 4G 起，Ubuntu 22.04/24.04
- 数据库：云 MySQL 8.0（不要自己装 MySQL 暴露公网）
- 对象存储：COS
- SSL：免费 DV 证书即可

### 8.2 部署顺序

1. 域名解析：
   - `api.example.com` → 服务器 IP
   - `media.example.com` → COS/CDN
2. 服务器安装 Docker。
3. 拉代码，配置 `.env`：
   - 强 JWT_SECRET
   - 强管理员密码
   - MySQL 内网地址
   - COS/微信支付/内容安全参数
4. 启动后端（仅监听 127.0.0.1:8080）。
5. Nginx/Caddy 反向代理 + HTTPS：
   - 只暴露 80/443
   - 8080/3306 不对外
6. 小程序后台配置合法域名。
7. 防火墙：只开 22/80/443。
8. 备份、日志、监控。

Caddy 最简配置：

```caddyfile
api.example.com {
    reverse_proxy 127.0.0.1:8080
}
```

Nginx 思路：

```nginx
server {
    listen 443 ssl;
    server_name api.example.com;
    ssl_certificate /etc/ssl/fullchain.pem;
    ssl_certificate_key /etc/ssl/privkey.pem;
    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 8.3 生产配置

- `SPRING_PROFILES_ACTIVE=production`
- `app.payment-mode=WECHAT`
- `TEST_SUCCESS` 不可用
- 管理后台强密码
- 关闭 H2 console
- 关闭 dev 管理员默认账号
- 上传目录不挂公网静态
- 日志脱敏：手机号、身份证、密钥、token

---

## 9. 上线前检查表

复制到备忘录，逐项打勾：

- [ ] 认证材料走私有桶，匿名/其他用户 403/404
- [ ] 管理员查看认证有鉴权 + 5 分钟临时 URL + 审计
- [ ] 身份证号/信用代码加密存储，旧明文已迁移删除
- [ ] 私有桶未绑定 CDN/公网域名
- [ ] 帖子图片/视频走 COS + CDN
- [ ] 小程序 request/uploadFile/downloadFile 域名已配置
- [ ] 全站 HTTPS，HTTP 自动跳转
- [ ] 8080/3306 不对公网开放
- [ ] 管理员强密码，默认账号已禁用
- [ ] 数据库每日备份，做过恢复演练
- [ ] 微信内容安全 msgSecCheck 已接
- [ ] 图片 mediaCheckAsync + 回调已接
- [ ] 内容安全异常时保持 PENDING，不自动放行
- [ ] 视频有审核方案（点播审核/抽帧/人工）
- [ ] 微信支付商户号/证书/APIv3/回调齐全
- [ ] 真实 10 元支付、退款、重复回调测试通过
- [ ] 正式环境禁用 TEST 支付
- [ ] 隐私政策/用户隐私保护指引已配置
- [ ] 真机全链路验收（登录/手机号/发布/审核/置顶/认证/客服）
- [ ] 监控/告警/日志已接
- [ ] 旧公开认证 URL 全部失效

---

## 10. 你需要提供/开通什么

按优先级：

1. **腾讯云账号**（实名）+ COS + KMS
2. **域名 + 备案 + SSL**
3. **服务器**（或云托管）
4. **微信支付商户号 + API 证书 + API v3 密钥 + 序列号**
5. **公网 HTTPS 回调地址**
6. 微信小程序后台管理员权限（配置域名/IP白名单/消息推送/隐私）

不要把这些发到公开群：

- AppSecret
- 商户私钥
- API v3 密钥
- 数据库密码
- JWT_SECRET
- 云 CAM SecretKey

可以放在服务器 `.env` 或密钥管理，权限 600。

---

## 11. 常见坑

1. **UUID 不等于私有**：`/uploads/xxxx.jpg` 只要公开路由存在，就能被访问。
2. **认证桶千万不能开 CDN**，否则等于公开。
3. **API v3 密钥不是商户 API 密钥**，是 32 位字符串。
4. **支付回调不能填 localhost**，微信服务器访问不到。
5. **内容安全 access_token 需要 IP 白名单**，否则接口失败。
6. **mediaCheckAsync 是异步的**，提交后不能立刻发布，要等回调/人工。
7. **视频不要只依赖微信图片检测**，要单独方案。
8. **小程序合法域名必须 HTTPS + 备案**，不能用 IP。
9. **TEST_SUCCESS 不能出现在生产**。
10. **MySQL 命令行显示 `?` 不一定是数据坏了**，先看 `HEX()` 或小程序；本项目已验证中文数据正常。
11. **不要把 `.env` 提交 Git**。
12. **备份没恢复演练等于没有备份**。

---

## 12. 建议执行顺序

| 时间 | 做什么 |
|---|---|
| 今天 | 停止真实证件测试；管理员改强密码；数据库备份；域名/HTTPS 准备 |
| 第 1–2 天 | 认证材料私有桶 + 管理员鉴权 + 字段加密；旧数据迁移 |
| 第 3 天 | 帖子图片/视频上 COS + CDN；小程序域名配置 |
| 第 4–5 天 | 微信内容安全文本/图片 + 回调 + 后台展示 |
| 商户参数到齐后 1–2 天 | 微信支付 v3 + 回调 + 退款 + 对账 |
| 上线前 1 天 | 全链路真机验收 + 备份恢复演练 + 监控 |

---

## 13. 我能帮你做什么

你不需要自己写代码。你只需要：

1. 开通云账号/商户号，拿到参数；
2. 把参数放进服务器 `.env`（或告诉我路径，不要发群）；
3. 按本教程的控制台步骤操作，遇到界面找不到就截图问我；
4. 我负责代码改造、迁移脚本、联调和验收。

建议下一步先做 **认证材料私有化**，因为这是当前唯一会直接泄露用户身份证/营业执照的风险。你确认后，我可以先把代码改成：

- `purpose=cert` 私有上传
- 管理员鉴权临时 URL
- 身份证号/信用代码 AES-GCM 加密
- 旧数据迁移脚本
- 自动化验收测试

然后再接 COS/内容安全/支付。
