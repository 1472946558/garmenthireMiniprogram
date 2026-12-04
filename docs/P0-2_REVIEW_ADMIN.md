# P0-2 审核与后台改造记录

> 状态：代码完成，H2 测试与 MySQL/Docker 冒烟通过；真实微信内容安全接口、后台视觉验收待外部条件。
>
> 关联：[`CLIENT_REQUIREMENTS.md`](CLIENT_REQUIREMENTS.md)、[`REVIEW_RULES.md`](REVIEW_RULES.md)、[`DATA_MODEL.md`](DATA_MODEL.md)

## 1. 目标

- 管理员登录：老板=超级管理员，你=运营管理员。
- 待审核列表、详情、通过、驳回（R01–R10）。
- 用户申诉、后台处理。
- 客户抽查：随机抽取、合格/不合格、不合格下架。
- 举报处理：核实下架/驳回。
- 发布敏感词预审。
- 可用的 Web 管理后台，不依赖 Node 构建。

## 2. 管理员登录与角色

### 2.1 账号

- 开发环境自动创建：
  - `admin / admin123`（超级管理员，ADMIN）
  - `ops / ops123`（运营管理员，OPS）
- 生产环境通过环境变量创建：
  - `ADMIN_USERNAME` / `ADMIN_PASSWORD`
  - `OPS_USERNAME` / `OPS_PASSWORD`
- 生产环境不得使用开发默认密码。
- 密码 BCrypt 存储，管理员登录失败统一提示“账号或密码错误”。

### 2.2 Token 与权限

- 用户 token：`subjectType=USER`，权限 `ROLE_USER`。
- 超级管理员：`subjectType=ADMIN`、`role=ADMIN`，权限 `ROLE_ADMIN` + `ROLE_OPS`。
- 运营管理员：`subjectType=OPS`、`role=OPS`，权限 `ROLE_OPS`。
- 用户 token 不能访问 `/api/v1/admin/**`。
- 管理端接口在 dev 也由控制器强制 `AuthContext.requireAdmin()`，不只依赖 Security 配置。

### 2.3 接口

| 接口 | 作用 |
|---|---|
| `POST /api/v1/admin/auth/login` | 管理员登录 |
| `GET /api/v1/admin/auth/me` | 当前管理员 |
| `POST /api/v1/admin/auth/logout` | 退出（前端清 token） |

## 3. 审核接口

| 接口 | 作用 |
|---|---|
| `GET /api/v1/admin/reviews/pending?page=1&pageSize=20` | 待审核列表 |
| `GET /api/v1/admin/reviews/{postId}` | 审核详情 + 历史 |
| `GET /api/v1/admin/reviews/reasons` | R01–R10 理由 |
| `POST /api/v1/admin/reviews/{postId}/approve` | 通过，`{note}` |
| `POST /api/v1/admin/reviews/{postId}/reject` | 驳回，`{reasonCode,note}` |

- 通过：`posts.status=PUBLISHED`，写入 `published_at/refresh_at`，切换 `published_revision_id`，写 `post_reviews` + `audit_logs`。
- 驳回：`posts.status=REJECTED`，`post_revisions.review_reason` 保存“代码 + 理由 + 备注”，写历史与审计。
- 驳回理由：R01 联系方式、R02 内容不完整、R03 分类区域、R04 图片、R05 重复、R06 虚假、R07 押金/培训费/黑中介、R08 违法违规、R09 广告法、R10 其他。

## 4. 申诉

### 4.1 用户端

| 接口 | 作用 |
|---|---|
| `POST /api/v1/appeals` | 对已驳回信息申诉，`{postId,reason,evidenceJson}` |
| `GET /api/v1/me/appeals` | 我的申诉 |

- 只能申诉本人信息，状态必须是 `REJECTED`。
- 同一信息只能有一条待处理申诉。
- 提交后 `posts.status=APPEALING`，信息不展示。

### 4.2 管理端

| 接口 | 作用 |
|---|---|
| `GET /api/v1/admin/appeals?status=PENDING` | 待处理申诉 |
| `POST /api/v1/admin/appeals/{id}/resolve` | `{approved,note}` |

- 通过：恢复 `PUBLISHED`，更新时间，写 `post_reviews` 与审计。
- 维持驳回：保持 `REJECTED`。
- 处理结果写入 `handle_result/handled_at`。

## 5. 客户抽查

| 接口 | 作用 |
|---|---|
| `GET /api/v1/admin/spot-checks/candidates?limit=10` | 随机抽取已发布信息 |
| `POST /api/v1/admin/spot-checks` | `{postId,result:PASS/FAIL,note}` |
| `GET /api/v1/admin/spot-checks/history?limit=20` | 抽查历史 |

- 不合格：信息 `OFFLINE`，取消有效置顶，写审计。
- 合格：只记录抽查结果。
- 抽查记录用于审核员考核。

## 6. 举报处理

| 接口 | 作用 |
|---|---|
| `GET /api/v1/admin/reports?status=PENDING` | 待处理举报 |
| `POST /api/v1/admin/reports/{id}/resolve` | `{action:OFFLINE/DISMISS,note}` |

- 核实下架：信息 `OFFLINE`，取消置顶，举报状态 `HANDLED`。
- 驳回举报：举报状态 `REJECTED`，信息保留。
- 记录 `handled_by/handle_result/handled_at` 与审计。

## 7. 概览与审计

| 接口 | 作用 |
|---|---|
| `GET /api/v1/admin/stats` | 待审核/待申诉/待举报/今日发布/用户/抽查不合格/有效置顶 |
| `GET /api/v1/admin/audit-logs` | 最近 50 条审计日志 |

## 8. 敏感词预审

- `ContentSafetyService` 在发布时检查标题+正文。
- 拦截词：赌博、博彩、毒品、色情、裸聊、传销、代孕、诈骗、刷单、黑中介、办假证、办证、发票、枪支、爆炸物、迷药、押金、保证金、培训费、服装费、体检费。
- 对“押金/保证金/培训费/服装费/体检费”支持简单否定语境（如“不收取押金”）放行。
- 命中返回 400，提示具体禁止词，不写入数据库。
- 真实微信 `msgSecCheck/mediaCheckAsync` 仍需在正式环境接入；当前为本地敏感词基线。

## 9. 管理后台页面

访问：`http://127.0.0.1:18085/admin/`

- 登录页：账号/密码。
- 概览：待审核、待申诉、待举报、今日发布、用户、抽查不合格、有效置顶。
- 待审核：列表、详情、通过、驳回（理由+备注）。
- 举报：核实下架/驳回。
- 申诉：通过/维持驳回。
- 抽查：随机候选、合格/不合格、历史。
- 审计：最近操作。
- 纯静态 HTML/CSS/JS，由 Spring Boot `/admin/**` 提供，无 Node 构建依赖。

## 10. 数据库

H2/production 新增 `V6__admin_review.sql`：

- `admin_users`
- `post_reviews`
- `post_appeals`
- `post_spot_checks`
- `reports.handled_by/handle_result`

## 11. 验证

### 11.1 自动化测试

`mvn clean test`：

- AdminFlowTest：6/6
- AuthFlowTest：8/8
- ContentSafetyServiceTest：4/4
- Fix01FoundationTest：7/7
- Fix01ProductionContractTest：3/3
- ProductionSecurityTest：1/1
- 合计 29 项通过，0 失败
- MySql84FoundationIT 仍受 Docker socket 限制跳过

### 11.2 MySQL/Docker

- 重建 `backend-dev`，MySQL dev 从 v5 升到 v6。
- 管理员登录 `admin/admin123` 成功。
- 待审核详情、通过、公开详情可访问。
- 抽查候选接口返回数据。
- 敏感词“押金”返回 400；否定语境“不收取押金”返回 200。
- `/admin/`、`/admin/admin.css`、`/admin/admin.js` 均 200。

## 12. 未完成/待确认

- 微信 `msgSecCheck`/`mediaCheckAsync` 正式接入（需要 AppID/Secret、内容安全配置）。
- 管理后台视觉/点击人工验收（浏览器打开 `/admin/`）。
- 生产管理员强密码必须通过环境变量配置，不能使用 dev 默认值。
- 细粒度 RBAC（退款、价格、配置仅超级管理员）尚未拆分；当前两类管理员都可审核/处理举报/抽查/申诉。
- 已发布信息编辑后的审核策略、分页筛选、导出、批量审核尚未做。
- 客户抽查比例/频次配置尚未做，当前为随机 10 条候选。

## 13. 下一步（P0-3）

1. 置顶购买页：滑动 1–30 天、10 元/天、总价、到期时间。
2. 微信支付 v3 正式接入：下单、签名、回调验签、金额校验、幂等。
3. 时间规则：置顶/刷新更新最新展示时间，不保留原始发布时间。
4. 自行分享朋友圈/微信群提示与分享入口。
5. 我的订单、置顶状态、到期/续费。


## 14. 后台截图

登录页：

![后台登录](../evidence/P0-2/admin-login.png)

概览：

![后台概览](../evidence/P0-2/admin-dashboard.png)

审核详情：

![审核详情](../evidence/P0-2/admin-review-detail.png)
