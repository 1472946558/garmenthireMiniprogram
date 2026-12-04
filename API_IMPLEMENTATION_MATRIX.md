# API_IMPLEMENTATION_MATRIX

## FIX-01 生产安全边界

生产 profile 使用 `ProductionSecurityConfig`：健康检查、公开站点/分类/公开配置可访问；后台审核、下架、免费置顶、支付通知等未认证请求默认拒绝。A01/P07 完成认证主体后再收窄到角色/用户归属授权。本轮没有把测试支付暴露到生产 profile。

| API | 实现 | 验证 |
|---|---|---|
| GET `/api/v1/posts` | 已实现，站点/分类/关键词/分页/hasMore/有效置顶排序 | HTTP PASS |
| GET `/api/v1/categories` | 已实现 | HTTP PASS |
| GET `/api/v1/sites` | 已实现 | HTTP PASS |
| GET `/api/v1/config/public` | 已实现，客服微信号后端配置 | HTTP PASS |
| POST `/api/v1/posts` | 已实现，保存 user/site/category，初始化 PENDING | HTTP PASS |
| POST `/api/v1/admin/posts/{id}/review` | 已实现，通过/驳回 | HTTP PASS |
| POST `/api/v1/admin/posts/{id}/offline` | 已实现，下架并取消有效置顶 | 代码覆盖 |
| GET `/api/v1/pin/config` | 已实现，1000 分/天 | HTTP PASS |
| POST `/api/v1/orders/pin` | 已实现，测试支付/金额计算/幂等 | HTTP PASS |
| POST `/api/v1/payment/notify` | 已实现，订单状态确认入口 | 代码覆盖 |
| POST `/api/v1/admin/pins/free` | 已实现 | 代码覆盖 |
| POST `/api/v1/admin/pins/{id}/revoke` | 已实现 | 代码覆盖 |
| POST `/api/v1/admin/pins/refresh` | 已实现，手动触发刷新 | 代码覆盖 |
| POST/DELETE `/api/v1/favorites` | 已实现，用户收藏切换及状态回传 | HTTP PASS |
| POST `/api/v1/reports` | 已实现，原因、说明、幂等请求号入库 | HTTP PASS |
| GET `/api/v1/posts/{id}` | 已实现，公开详情、分类专属字段、收藏及置顶状态 | HTTP PASS |
| GET `/api/v1/config/public` | 已返回客服微信号及客服二维码资源路径 | HTTP PASS |
# FIX-01.3 运行环境修复记录

## T01.6-A

| 接口 | 实现 | 数据源 |
|---|---|---|
| `GET /api/v1/filter-dictionaries` | 已实现，公开 GET | MySQL 字典表 |
| `GET /api/v1/posts` 的 `subSiteId/filterOptionId` | 已实现 | `posts` + `post_filter_relations` |
| `GET /api/v1/sites/{id}/children` | 已实现 | `sites.parent_id` |
| `GET /api/v1/categories/{id}/filters` | 已实现 | 分类筛选字典表 |

## T02-A 发布表单

| 能力 | 实现 | 持久化 |
|---|---|---|
| 六类动态表单 | 小程序 `pages/publish/index` | 统一 `POST /api/v1/posts` |
| 分类专属字段 | TypeScript 字段定义 | `posts.extra_data` JSON |
| 站点/三级站点 | `/sites`、`/sites/{id}/children` | `posts.site_id` 保存实际归属 |

| 项目 | 实际结果 |
|---|---|
| 本地 API | `http://127.0.0.1:18085/api/v1` |
| 分类 | HTTP 200，六大分类 |
| 站点 | HTTP 200，5组公开分组、28个有效站点 |
| Feed | HTTP 200，按 siteId 隔离 |
| 开发数据 | 每个公开站点30条，合计840条 |

| Wallet | `GET /wallet/packages`, `GET /wallet`, `GET /wallet/orders`, `POST /wallet/recharge-orders`, `POST /wallet/payment-notify` | Java `WalletService` + MySQL wallet tables | T02 payment foundation; real WeChat merchant signing pending |
