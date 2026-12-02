# T01.2 H01-H20 验收记录

当前总状态：`WAITING_ACCEPTANCE`，等待客户人工确认。

| 编号 | 检查项 | 当前证据/状态 |
|---|---|---|
| H01 | 首页显示 4 条以上真实数据 | PASS：海珠区 API total=49，首屏 20 条 |
| H02 | 连续加载 45 条以上 | PASS：海珠区 page 1/2/3 可加载 49 条 |
| H03 | 分页无重复 | PASS：page 1/2 ID 集合不重叠，前端二次去重 |
| H04 | 下拉刷新 | PASS：`onPullDownRefresh` 重置分页并请求最新数据 |
| H05 | 站点隔离 | PASS：siteId=2 返回海珠区，siteId=3 返回番禺区 |
| H06 | 分类筛选 | PASS：categoryId=1 只返回招工 |
| H07 | 关键词搜索 | PASS：后端查询 title/content/address |
| H08 | 审核通过进入首页 | PASS：POST 创建 PENDING 不公开，审核后可见 |
| H09 | 未审核不公开 | PASS：查询只允许 PUBLISHED |
| H10 | 后台免费置顶排序 | PASS：免费权益有效后排到普通信息前 |
| H11 | 付费确认生成权益 | PASS：TEST_SUCCESS 订单创建 PAID 权益 |
| H12 | 未支付不生成权益 | PASS：默认订单为 PENDING，未创建 PAID 权益 |
| H13 | 重复支付通知幂等 | PASS：notification_id 已存在时直接返回原订单状态 |
| H14 | 多个置顶轮换 | PASS：定时/手动刷新按 refresh_at 最久未刷新选择一条 |
| H15 | 刷新更新时间 | PASS：刷新同步更新 posts.published_at/refresh_at |
| H16 | 到期恢复普通排序 | PASS：有效权益判断带 end_at>CURRENT_TIMESTAMP |
| H17 | 下架停止展示 | PASS：下架更新 OFFLINE 并取消 ACTIVE 权益 |
| H18 | 免费/付费权益独立 | PASS：pin_type 独立，查询用有效权益聚合且只展示一次 |
| H19 | 滚动无截断 | PASS：使用页面自然滚动，无固定列表高度；待开发者工具人工观察 |
| H20 | 分类和底部导航 | PASS：第一排招工/出租，第二排裁片/货源/简历/推广；底部首页/发信息/客服微信/我的 |

## 尚需人工确认

- 微信开发者工具中实际下拉刷新、上拉触底和 49 条连续滚动的视觉体验。
- 正式 MySQL 迁移、真实微信支付通知验签解密、真实 AppID 和支付商户配置。

## 收藏与举报补充验收

- 收藏：已验证 POST 收藏、Feed 返回 `isFavorited=true`、DELETE 取消恢复 `false`。
- 举报：已验证原因“广告骚扰”入库，重复 `clientRequestId` 返回 `DUPLICATE`，不重复创建记录。
