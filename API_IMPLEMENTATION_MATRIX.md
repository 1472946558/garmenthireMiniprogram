# API_IMPLEMENTATION_MATRIX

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
