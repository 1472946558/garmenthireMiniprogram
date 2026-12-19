#!/usr/bin/env bash
set -euo pipefail

DB_URL="${MYSQL_DEV_URL:?MYSQL_DEV_URL is required}"
DB_USER="${MYSQL_DEV_USER:?MYSQL_DEV_USER is required}"
DB_PASSWORD="${MYSQL_DEV_PASSWORD:?MYSQL_DEV_PASSWORD is required}"

case "$DB_URL" in
  *garment_recruit_dev*) ;;
  *) echo "ERROR refusing to seed non-dev database: $DB_URL" >&2; exit 1 ;;
esac

MYSQL_PWD="$DB_PASSWORD" mysql --protocol=tcp -h 127.0.0.1 -P 3307 -u "$DB_USER" garment_recruit_dev <<'SQL'
INSERT INTO users(openid,nickname,status) VALUES ('dev-user','开发测试用户','ACTIVE')
ON DUPLICATE KEY UPDATE nickname=VALUES(nickname),status='ACTIVE';
DELETE pfr FROM post_filter_relations pfr JOIN posts p ON p.id=pfr.post_id WHERE p.title LIKE '开发测试-%';
DELETE FROM posts WHERE title LIKE '开发测试-%';
CREATE TEMPORARY TABLE IF NOT EXISTS fix01_numbers (n INT PRIMARY KEY);
DELETE FROM fix01_numbers;
INSERT INTO fix01_numbers(n) VALUES (0),(1),(2),(3),(4),(5),(6),(7),(8),(9),(10),(11),(12),(13),(14),(15),(16),(17),(18),(19),(20),(21),(22),(23),(24),(25),(26),(27),(28),(29);
INSERT INTO posts(user_id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,refresh_at)
SELECT u.id, MOD(n.n,6)+1, s.id,
       CONCAT('开发测试-',s.name,'-',LPAD(n.n+1,2,'0')),
       CONCAT('用于微信开发者工具真实 MySQL 验收的测试信息，站点：',s.name,'，序号：',n.n+1),
       CASE WHEN MOD(n.n,6)+1=5 THEN JSON_OBJECT(
           'seed','FIX-01.3','site',s.name,'sequence',n.n+1,
           'resumeName',CONCAT('测试求职者',n.n+1),'gender',IF(MOD(n.n,2)=0,'男','女'),
           'age',CAST(20+n.n AS CHAR),'jobSeeking','平车','nativePlace','广东省广州市',
           'expectedSalary','8000-10000','expectedLocation',s.name,'experience','3年',
           'categoryCode','RESUME','schemaVersion','T02-A','filterOptionIds',JSON_ARRAY(),'filterOptionNames',JSON_ARRAY())
       ELSE JSON_OBJECT('seed','FIX-01.3','site',s.name,'sequence',n.n+1) END,
       '开发测试联系人', CONCAT('1380000',LPAD(s.id,2,'0'),LPAD(n.n,2,'0')),
       CASE WHEN MOD(n.n,6)+1=5 THEN NULL ELSE CONCAT(s.name,'开发测试地址') END,
       'PUBLISHED',FALSE,DATE_SUB(UTC_TIMESTAMP(3), INTERVAL n.n MINUTE),DATE_SUB(UTC_TIMESTAMP(3), INTERVAL n.n MINUTE)
FROM users u JOIN sites s ON s.level IN (2,3) AND s.enabled=TRUE CROSS JOIN fix01_numbers n
WHERE u.openid='dev-user';
INSERT IGNORE INTO post_filter_relations(post_id,option_id)
SELECT p.id, o.id
FROM posts p
JOIN category_filter_groups g ON g.category_id=p.category_id
JOIN category_filter_options o ON o.group_id=g.id
WHERE p.title LIKE '开发测试-%'
  AND o.sort_order = (MOD(CAST(JSON_UNQUOTE(JSON_EXTRACT(p.extra_data,'$.sequence')) AS UNSIGNED) - 1,
      (SELECT COUNT(*) FROM category_filter_options oo WHERE oo.group_id=g.id)) + 1) * 10;
SQL

MYSQL_PWD="$DB_PASSWORD" mysql --protocol=tcp -h 127.0.0.1 -P 3307 -u "$DB_USER" garment_recruit_dev -e "SELECT COUNT(*) AS dev_users FROM users WHERE openid='dev-user'; SELECT COUNT(*) AS dev_posts FROM posts WHERE title LIKE '开发测试-%'; SELECT site_id,COUNT(*) AS posts FROM posts WHERE title LIKE '开发测试-%' GROUP BY site_id ORDER BY site_id;"
