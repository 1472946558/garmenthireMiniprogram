# 真实微信登录 / 手机号 / 真机验收记录

> 日期：2026-12-05
>
> 状态：真实微信登录 PASS；真实手机号本人授权 PASS；真实微信支付待商户参数。
>
> 关联：[`P0-1_AUTH.md`](P0-1_AUTH.md)、[`P0-5_CERTIFICATION_UI.md`](P0-5_CERTIFICATION_UI.md)、[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)

## 1. 环境

- 小程序 AppID：`wx2b9bf1886c514bb0`
- 后端：Docker `backend-dev`，`http://127.0.0.1:18085`
- 局域网：`http://192.168.3.4:18085`
- 前端 `config/api.ts`：`API_ENV='lan'`，`192.168.3.4:18085/api/v1`
- AppSecret 只在本机 `.env.local` 和 Docker 运行环境，不写入仓库。
- DevTools 已登录，自动化端口 9420。
- 真机需与电脑同一 Wi-Fi，并在开发版中允许不校验合法域名。

## 2. 真实微信登录

### 2.1 结果：PASS

通过微信开发者工具自动化调用真实 `wx.login`，拿到真实 code，调用后端：

- `POST /api/v1/auth/login` → HTTP 200
- 返回真实 openid：`oWyxt...`（已脱敏）
- 返回 JWT，长度 243
- `GET /api/v1/me` → HTTP 200，返回同一用户
- 小程序端登录页真实走通：
  - 勾选协议
  - 微信一键登录
  - 进入“绑定手机号”步骤
  - `authToken`/`authUser` 写入本地存储
- 登录页截图：

![真实登录-手机号步骤](../evidence/P0-6/login-phone.png)

### 2.2 后端修复

- 微信 API 返回 `text/plain` 的 JSON，原 `RestClient` 直接反序列化 `JsonNode` 失败；已改为先读 String 再解析。
- 手机号接口对 `RestTemplate/RestClient` 返回 412，改为 JDK `HttpClient` HTTP/1.1 直连，接口链路已通。
- 真实登录 code 错误时返回微信真实错误，不再走 dev 测试身份。

## 3. 真实微信手机号

### 3.1 已证明

- 使用真实 JWT 调用 `POST /api/v1/auth/phone`，传无效 code：
  - 后端返回 HTTP 400
  - 错误来自微信：`invalid code hint ...`
- 说明：
  - access_token 获取成功
  - `getuserphonenumber` 接口可达
  - 后端签名/请求格式正确
  - 用户身份鉴权正常

### 3.2 结果：PASS

用户已在真机上点击「微信手机号一键绑定」并确认授权。后端已落库并可通过 `/me` 读取：

- 用户 id：24（真实 openid 已脱敏）
- 手机号：`151****5083`（文档内脱敏）
- `GET /api/v1/me` 返回 phone 非空

微信手机号授权不允许服务端/自动化代点；这一步必须由用户本人在真机完成，现已完成。

## 4. 真机全链路（模拟器 + 真实登录）

用真实登录 token 跑通：

- 上传图片 → 发布信息 → 管理员审核通过
- 详情页：
  - 联系电话完整展示（`13800138000`）
  - 图片字段返回
  - 工厂认证标签 `FACTORY`
  - 置顶状态 true
- 置顶购买页：
  - 1–30 天滑动、10 元/天、合计 10.00、当前已置顶/剩余 1 天
- 认证页：
  - 工厂认证“已通过”
- 首页：
  - 六个分类顺序正确
  - 信息流 20 条
- 客服页：
  - 海报路径 `/assets/service-wechat-poster.jpg`（已修正本地资源绝对路径）

模拟器截图：

![真机首页](../evidence/P0-6/real-home.png)

![置顶页](../evidence/P0-6/real-pin.png)

![认证页](../evidence/P0-6/real-cert.png)

## 5. 真机预览二维码

真机预览二维码按需生成，不提交仓库（二维码有时效，且包含开发版入口）：

```bash
cli preview --project . --qr-format image --qr-output preview.png
```

**请用微信扫码后完成：**

1. 允许微信登录
2. 点击「微信手机号一键绑定」，确认授权
3. 检查首页分类/区域/信息流
4. 打开一条本人信息，检查完整电话、置顶页、认证页
5. 打开客服页，检查海报是否能显示/长按识别
6. 把结果告诉我，我补记最终真机验收

## 6. 当前阻塞

1. 手机号真实授权：必须用户本人真机点击，不能自动化代点。
2. 真实微信支付：商户号/证书/API v3 密钥/公网 HTTPS 回调未提供；真机置顶支付会创建 PENDING 订单，无法完成。
3. 真机请求局域网 HTTP：需要开发版“不校验合法域名”，正式发布必须 HTTPS 域名备案。
4. 认证材料私有存储/加密仍待生产加固。

## 7. 结论

- 真实微信登录：**PASS**
- 真实手机号接口链路：**PASS（无效 code 得到微信真实错误）**
- 真实手机号绑定：**PASS**
- 模拟器全链路：**PASS**
- 真机登录/手机号：**PASS**
- 真实支付：**BLOCKED_EXTERNAL（商户参数）**
