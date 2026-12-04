# T01.6-A 数据库实际结果

- MySQL：8.4.9。
- 表：`category_filter_groups`、`category_filter_options`、`post_filter_relations`。
- 字典组：JOB=8、GARMENT_TYPE=7、TRANSFER_TYPE=3。
- 开发种子：`dev_users=1`、`dev_posts=1860`、三级站点开发信息 1020 条；筛选关联按测试序号分配到各业务选项。
- 种子脚本已修复为先删除 `post_filter_relations` 再删除开发帖子，可重复执行。
