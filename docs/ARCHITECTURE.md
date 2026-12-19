# 架构与维护约定

本文档描述当前代码的实际组织方式，而不是理想化目标。新增功能时优先遵循本文约定。

## 1. 仓库边界

- `miniprogram/`：唯一会进入微信代码包的小程序源码目录。
- `server/`：Spring Boot 后端与后台管理页面。
- `docs/`、`evidence/`：设计、验收和历史记录，不参与小程序打包。
- 根目录的其他文件：项目配置、部署脚本、本地预览产物。小程序图片/音频总量只统计 `miniprogram/` 内资源。

## 2. 小程序分层

```
pages/       页面与生命周期
services/    API、登录态、站点、展示规则、视频/图片等通用逻辑
config/      跨页面共享的业务开关与常量
templates/   跨页面 WXML 模板
styles/      跨页面样式片段
types/       全局 TypeScript 类型声明
```

依赖方向固定为：`pages -> services/config -> types`。服务层不反向引用页面。

当前共享配置：

- `config/category.ts`：分类顺序、需要手填标题的分类、不请求筛选字典的分类。
- `config/service.ts`：客服电话、微信号和二维码默认图。
- `config/site.ts`：默认站点、站点根排序、三级片区规则。
- `config/features.ts`：变现功能开关。
- `services/api.ts`：统一请求、错误类型、鉴权和上传。
- `services/post-display.ts`：标题去重、求职模板展示、相对时间、extraData 解析。

新增页面必须注册到 `app.json`。`pages/list`、`pages/sites` 已被首页统一站点/分类筛选取代；`pages/resume` 已被「发布求职信息」表单和首页「简历库」分类取代。如以后需要兼容外部旧链接，应单独增加兼容跳转页，不再复制一套列表实现。

## 3. 后端分层

```
com.garment.recruit
├─ admin/      后台审核、申诉、认证、抽查
├─ auth/       登录、JWT、权限上下文
├─ catalog/    分类、站点、字段字典
├─ common/     通用响应、工具、错误处理
├─ config/     公共配置与生产安全配置
├─ merchant/   商家账号与商家审核
├─ pin/        置顶权益与刷新
├─ post/       发布、修订、feed、审核与有效期
├─ social/     收藏、举报
└─ wallet/     钱包与支付
```

后端仍以 Spring JDBC 为主，没有引入 ORM。当前策略是保持简单，优先收拢频繁变化的业务规则，而不是机械增加 Repository 层。

已收拢的领域规则：

- `PostValidityPolicy`：招工永久有效，其他分类发布后 30 天。
- `PostPublicationService`：统一审核通过/申诉恢复时的发布状态 SQL，避免各审核入口重复写 `published_at`、`refresh_at`、`expire_at` 和 revision 指针。

后续改动发布、审核、申诉流程时，应复用这两个类。若发现某条发布路径绕过它们，优先修正调用点，而不是再复制一份 SQL。

## 4. 数据与迁移

- `server/src/main/resources/db/migration/production`：MySQL 生产迁移。
- `server/src/main/resources/db/migration/h2`：测试用 H2 迁移，必须与生产迁移保持结构一致。
- 新增字段或业务状态变更：迁移 + 后端测试 + 必要时更新 `scripts/seed-dev-mysql.sh`。

## 5. 质量门禁

- 小程序：`npm run verify:miniprogram`（TypeScript 类型检查 + ESLint）。
- 后端：`mvn -f server/pom.xml test`。
- 发布前：再执行微信开发者工具编译/预览，确认页面跳转、扫码进入和真机图片加载。
- `project.config.json` 的 `minified`、`uploadWithSourceMap` 和 `lazyCodeLoading` 不要回退。

## 6. 已知技术债

1. 后端仍有部分 Controller 直接写 SQL，暂不做全量 Repository 化。
2. 管理后台前端仍是单文件 `admin.js`，功能增长后再拆模块。
3. 小程序没有端到端自动化测试，核心页面仍依赖开发者工具和真机验收。
4. `docs/` 保留历史阶段文档；当前口径以本文件、`README.md` 和 `PROJECT_STATUS.md` 为准。
