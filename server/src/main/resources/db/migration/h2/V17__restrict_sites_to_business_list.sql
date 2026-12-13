INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES (10000,NULL,1,'广东省',30,TRUE);

UPDATE sites SET parent_id=10000, level=2,
  sort_order=CASE name WHEN '佛山市' THEN 10 WHEN '中山市' THEN 20 WHEN '东莞市' THEN 30 WHEN '清远市' THEN 40 WHEN '肇庆市' THEN 50 WHEN '揭阳市' THEN 60 ELSE sort_order END
WHERE level=1 AND name IN ('佛山市','中山市','东莞市','清远市','肇庆市','揭阳市');

UPDATE posts SET site_id=(SELECT parent_id FROM sites s WHERE s.id=posts.site_id)
WHERE site_id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE c.level=3 AND (p.name <> '番禺区' OR c.name NOT IN ('大石','南村','南浦','石基','化龙'))
);

UPDATE post_revisions SET site_id=(SELECT parent_id FROM sites s WHERE s.id=post_revisions.site_id)
WHERE site_id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE c.level=3 AND (p.name <> '番禺区' OR c.name NOT IN ('大石','南村','南浦','石基','化龙'))
);

UPDATE sites SET enabled=FALSE
WHERE level=3 AND id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE p.name <> '番禺区' OR c.name NOT IN ('大石','南村','南浦','石基','化龙')
);

UPDATE sites SET sort_order=10 WHERE level=1 AND name='广州市';
UPDATE sites SET sort_order=20 WHERE level=1 AND name='赣州市';
UPDATE sites SET sort_order=30 WHERE level=1 AND name='广东省';
UPDATE sites SET sort_order=40 WHERE level=1 AND name='湖北省';
