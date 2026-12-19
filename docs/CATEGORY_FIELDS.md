# 六大业务字段动态管理

> 日期：2026-12-11
>
> 状态：管理后台字段 CRUD + 前端动态渲染完成。

## 1. 需求

六类业务的字段不再写死在前端，管理员可以在后台随时：

- 新增字段
- 编辑字段名称、类型、必填、选项、排序
- 停用/启用字段
- 删除字段

前台发布页、详情页根据后台字段配置动态展示。

## 2. 字段表

`category_fields`：

| 字段 | 说明 |
|---|---|
| category_id | 所属分类 |
| field_key | 英文字段标识，写入 extraData |
| label | 中文名称 |
| field_type | TEXT / TEXTAREA / NUMBER / SELECT |
| required | 是否必填 |
| placeholder | 输入提示 |
| options_json | 下拉选项 |
| sort_order | 排序 |
| enabled | 启用/停用 |

## 3. 管理后台

新增「字段管理」tab：

- 选择分类
- 查看该分类全部字段
- 新增/编辑/删除
- 支持必填、启用、排序、下拉选项

接口：

| 操作 | 接口 |
|---|---|
| 公开字段 | `GET /api/v1/categories/{categoryId}/fields` |
| 后台列表 | `GET /api/v1/admin/category-fields?categoryId=` |
| 新增 | `POST /api/v1/admin/category-fields` |
| 编辑 | `PUT /api/v1/admin/category-fields/{id}` |
| 删除 | `DELETE /api/v1/admin/category-fields/{id}` |

## 4. 前端动态渲染

- 发布页按 `categoryId` 拉取字段
- 支持文本、数字、多行文本、下拉
- 必填字段前端校验，后端也校验
- 字段值写入 `extraData[fieldKey]`
- 编辑信息时回填字段值
- 详情页按字段配置显示标签，不再写死 FIELD_KEYS

## 5. 内置字段

已迁移原六类字段：

- 招工：招聘职位、招聘人数、工资待遇
- 出租/转让：无专用字段（转让类型、面积、价格已停用）
- 裁片外发：外发品类、加工数量、加工单价、交货时间（加工工序已停用）
- 寻找货源：货源品类（需求数量、价格要求已停用）
- 简历库：姓名、性别、年龄、意向岗位、籍贯、期望薪资、期望地点、工作经验
- 商业推广：不设置商家名称/经营服务，联系人使用通用 `contactName` 字段（必填）

## 6. 验证

- `CategoryFieldTest`：后台新增/编辑/删除字段，公开接口同步
- 全量测试 **46 项通过**
- 生产 V13 迁移已应用
- 生产后台「字段管理」页面已打开验证
- 前端 TypeScript/WXML/WXSS 编译通过

## 7. 注意

- 删除字段不会清理历史 `extraData`，只是不再展示
- 修改字段标识会影响新数据写入；历史数据按旧 key 保留
- 修改字段名称/选项是安全的
- 管理后台内容发布表单仍保留 extraData JSON 作为高级入口
