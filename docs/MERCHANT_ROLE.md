# 手机号识别商家 / 老板身份

> 日期：2026-12-11
>
> 状态：`PRODUCTION_ENABLED`，手机号白名单 + 小程序商家管理。

## 1. 当前规则

不是靠用户自己填一个“商家”选项，而是：

```text
微信手机号授权
  → 后端读取 users.phone
  → 匹配 merchant_accounts 白名单
  → 返回 merchantRole
```

手机号必须通过微信 `getPhoneNumber` 授权，客户端不能直接伪造。

## 2. 已配置手机号

| 手机号 | 身份 | 角色 |
|---|---|---|
| `17771276945` | 商家老板 | OWNER |
| `15118831785` | 老板 | OWNER |

两个都是 OWNER，可以管理全部内容。

## 3. 登录后

`GET /api/v1/me` 返回：

```json
{
  "phone": "15118831785",
  "merchantRole": "OWNER"
}
```

个人中心出现「商家管理」入口。

当前账号如果绑定的是其他手机号，需要：

```text
我的 → 绑定/更换手机号
```

重新授权为上述手机号，才会出现商家管理。

## 4. 商家管理页面

`pages/merchant/index`：

- 查看全部未删除信息
- 按待审核/已发布/已驳回/已下架筛选
- 查看联系电话、地址、机器审核状态
- 通过
- 驳回（填写原因）
- 下架
- 删除

商家管理是**用户端**，使用用户 JWT，不走 `/admin/`。

## 5. 后端接口

```text
GET    /api/v1/merchant/me
GET    /api/v1/merchant/posts?status=
POST   /api/v1/merchant/posts/{id}/approve
POST   /api/v1/merchant/posts/{id}/reject
POST   /api/v1/merchant/posts/{id}/offline
DELETE /api/v1/merchant/posts/{id}
```

每个接口都会重新检查手机号白名单，不能只靠前端隐藏按钮。

## 6. 安全

- 只认微信授权手机号
- 不在白名单返回 403
- 内容 RISKY 不能通过
- 操作写 audit_logs
- 删除为软删除
- 商家管理不暴露 admin 密码
- 管理员后台仍独立

## 7. 验证

- `MerchantFlowTest`：绑定 15118831785 → `/me` 返回 OWNER → 商家列表 → 通过信息 → 公开可见
- 生产 V14 已应用
- 生产临时用户验证：`/me` 返回 `merchantRole=OWNER`，`/merchant/posts` 200
- 全量测试 **47 项通过**

## 8. 注意

- 当前生产主账号手机号是 `15112335083`，不是两个老板号之一；需要在「我的 → 绑定/更换手机号」重新授权，或使用绑定对应手机号的微信登录。
- 手机号白名单修改需要改 `merchant_accounts`（后续可加后台页面）。
- 商家管理目前是平台老板级权限，能看到全部内容；如果以后要一个商家只看自己的内容，需要增加“商家-内容归属”字段。
