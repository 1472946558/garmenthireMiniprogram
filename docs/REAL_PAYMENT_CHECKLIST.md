# 真实微信支付接入清单

> **2026-12-05 更新**：客户确认首期免费，`MONETIZATION_ENABLED=false`；真实支付后置。本文档用于以后开通时准备参数。

> 当前状态：代码侧已有订单/权益/TEST 支付闭环；真实微信支付 v3 未接入。
>
> 关联：[`P0-3_PIN_PAYMENT.md`](P0-3_PIN_PAYMENT.md)、[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)

## 1. 必须提供的商户参数

请写入本机 `.env.local` 或部署环境变量，不要发到公开群/提交仓库：

| 变量 | 说明 |
|---|---|
| `WECHAT_MCH_ID` | 微信支付商户号 |
| `WECHAT_MCH_SERIAL_NO` | 商户 API 证书序列号 |
| `WECHAT_MCH_PRIVATE_KEY_PATH` | 商户 API 私钥文件路径（apiclient_key.pem） |
| `WECHAT_API_V3_KEY` | API v3 密钥（32 位） |
| `WECHAT_PAY_NOTIFY_URL` | 支付回调地址，必须是公网 HTTPS |
| `WECHAT_PAY_PLATFORM_CERT_PATH` | 可选，微信支付平台证书；不提供则用 API v3 密钥下载 |
| `WECHAT_APP_ID` | 已配置 |

还需要确认：

- 小程序 AppID 已绑定该商户号
- 商户号已开通 JSAPI 支付
- 小程序类目/资质支持支付
- 回调域名已备案、HTTPS 证书有效
- 商户 API 证书未过期

## 2. 回调地址

`WECHAT_PAY_NOTIFY_URL` 不能是 `127.0.0.1` 或局域网地址。微信服务器必须能访问，例如：

```text
https://api.your-domain.com/api/v1/payment/notify
```

本地开发如果暂时没有公网域名，需要：

- 使用 cloudflared/ngrok 等临时 HTTPS 隧道，或
- 部署到测试服务器，或
- 由客户提供可访问的回调地址

没有公网回调，支付可以调起，但订单无法可靠变为 PAID/开通权益。

## 3. 接入内容

1. 服务端微信支付 v3 JSAPI 下单，返回 `prepay_id`。
2. 生成 `timeStamp/nonceStr/package/signType/paySign`。
3. 小程序 `wx.requestPayment` 调起支付。
4. 回调验签、解密、金额校验、订单幂等。
5. 支付成功后开通置顶权益并更新时间。
6. 主动查单补偿、退款、对账。
7. 正式环境禁用 TEST 适配器。

## 4. 验收

- 真实 10 元置顶订单可调起微信支付。
- 支付成功后订单 PAID、权益生效、展示时间更新。
- 重复回调不重复加权益。
- 取消/失败订单不生效。
- 退款后权益按规则处理。
- 回调丢失时查单可补偿。

## 5. 当前代码状态

- `PinService` 已有订单、金额、天数、幂等、权益、时间规则。
- `TestPaymentGateway` 只在 dev/docker-dev 生效。
- `WechatPaymentGateway` 目前只是占位，缺少真实下单/签名/回调验签。
- `PinService.OrderResult` 需要补 `prepay`/支付参数，前端需要补 `wx.requestPayment`。
