# API 更新说明

> **2026-12-19 接口口径更新**
>
> - `GET /api/v1/filter-dictionaries?categoryCode=RESUME|RENT_TRANSFER` 返回空数组；首页和发布页不再显示这两类筛选。
> - 简历库 `extraData` 新增 `nativePlace`、`expectedSalary`；简历帖子的 `addressText` 保存为空，公开详情不展示地址。
> - 商业推广创建/编辑必须传 `contactName`，后端会校验；`merchantName`、`service` 字段已停用。
> - 招工发布、审核通过、后台发布、置顶和自动审核均返回 `expireAt = null`；其他分类仍为审核通过后 30 天。
> - `GET /api/v1/config/public` 继续返回 `serviceWechatId=fuzhuangxinxi` 和客服二维码资源路径。

## FIX-01 生产环境边界

生产 profile 要求 `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD` 外部注入，不提供默认数据库密码；Flyway 只加载 `db/migration/production`。未认证的审核、下架、免费置顶和支付通知接口默认返回 `403`，生产不会启用测试支付适配器。

T01.2 继续使用 `/api/v1` 和 `{code,message,data,requestId}` 响应。

## 首页信息流

`GET /api/v1/posts?siteId=2&categoryId=1&keyword=平车&page=1&pageSize=20`

T01.6-A 增加 `subSiteId`、`filterOptionId`；筛选字典使用 `GET /api/v1/filter-dictionaries?categoryCode=RECRUIT|OUTSOURCE|RENT_TRANSFER`。字典数据来自 MySQL，首页不再根据正文关键词假筛选。

三级站点兼容接口：

发布表单前端以“发布站点→选择区域”两级连续选择呈现，提交时仍使用真实 `siteId`，选择区域时使用下级站点 ID；接口契约不新增字段。

- `GET /api/v1/sites/{id}/children`：返回启用的下级业务区域，并返回 `officialName`、`siteCode`、`geoType`、`aliases`、`isFeatured` 等元数据。
- `GET /api/v1/categories/{id}/filters`：按分类 ID 返回同一套业务筛选字典。
- `GET /api/v1/posts?siteId=2&subSiteId=1012&categoryCode=RECRUIT&filterOptionId=1&page=1&pageSize=20`：示例为海珠区凤阳的招工平车信息池。

T02-A 发布统一调用 `POST /api/v1/posts`，公共字段写入帖子主表，分类专属字段以结构化 JSON 写入 `extraData`，不创建独立首页展示表。联系方式为审核通过后的公开字段，查看和拨号不触发支付接口。

`data` 返回 `list,total,page,pageSize,hasMore`。服务端只查询 `PUBLISHED`、公开时间存在、站点和分类启用的信息；有效置顶由权益表实时判断，排序为置顶组刷新时间倒序，再按普通信息公开时间倒序，最后按 ID 稳定排序。

- `GET /api/v1/posts/{id}?userId=1`：读取单条已公开信息详情，返回分类专属 `extraData`、地址、公开电话、收藏状态和置顶状态；已下架或不存在的信息返回 404。

- `GET /api/v1/config/public`：返回客服微信号和客服二维码资源路径，详情页点击“添加客服微信”后弹出二维码，支持长按保存或保存到相册。

## 发布与审核

- `POST /api/v1/posts`：写入 user/site/category 及内容，初始 `PENDING`。
- `POST /api/v1/admin/posts/{id}/review`：`approved=true` 才设置 `PUBLISHED` 和 `published_at`。
- `POST /api/v1/admin/posts/{id}/offline`：停止公开并取消有效置顶。

## 置顶与支付

- `GET /api/v1/pin/config`：默认 `priceFen=1000`、`dayHours=24`、刷新间隔 10 分钟。
- `POST /api/v1/orders/pin`：测试环境使用 `paymentMode=TEST_SUCCESS`；生产由 `WechatPaymentGateway` 严禁模拟成功。
- `POST /api/v1/payment/notify`：服务端确认支付成功后创建 PAID 权益，通知以订单状态幂等处理。

金币充值接口：

- `GET /api/v1/wallet/packages`：返回充值套餐，当前为 20/50/100/200 金币，1 金币按 1 元计价。
- `GET /api/v1/wallet?userId=1`：读取余额；正式环境需由登录身份替代客户端 userId。
- `GET /api/v1/wallet/orders?userId=1`：读取本人充值订单。
- `POST /api/v1/wallet/recharge-orders`：创建充值订单，金额由服务端按金币数量计算，使用 `idempotencyKey` 幂等。
- `POST /api/v1/wallet/payment-notify`：接收支付结果并幂等增加余额和流水；正式微信支付验签接入前不得把客户端结果当作成功。
- Docker 开发环境使用 `docker-dev` profile 连接 MySQL 开发库，并只在该 profile 启用 TEST 支付适配器；生产 profile 不启用该适配器，钱包读写接口需要后续真实登录身份授权。
- 管理员免费置顶、撤销和手动刷新接口见 `API_IMPLEMENTATION_MATRIX.md`。

## 收藏与举报

- `POST /api/v1/favorites`：收藏信息。
- `DELETE /api/v1/favorites/{postId}?userId=1`：取消收藏。
- `GET /api/v1/posts` 带 `userId` 时返回 `isFavorited`。
- `POST /api/v1/reports`：提交 `reason`、`description` 和 `clientRequestId`；重复请求号返回原举报记录，不重复入库。
# FIX-01.3 运行环境

本地微信开发者工具接口基址为 `http://127.0.0.1:18085/api/v1`。8080 端口由其他本机容器占用，不属于本项目。启动、检查、停止分别使用 `scripts/start-dev.sh`、`scripts/check-dev.sh`、`scripts/stop-dev.sh`。

