UPDATE sites SET sort_order=10 WHERE level=1 AND name='广州市';
UPDATE sites SET sort_order=20 WHERE level=1 AND name='赣州市';
UPDATE sites SET sort_order=30 WHERE level=1 AND name='佛山市';
UPDATE sites SET sort_order=40 WHERE level=1 AND name='中山市';
UPDATE sites SET sort_order=50 WHERE level=1 AND name='东莞市';
UPDATE sites SET sort_order=60 WHERE level=1 AND name='清远市';
UPDATE sites SET sort_order=70 WHERE level=1 AND name='肇庆市';
UPDATE sites SET sort_order=80 WHERE level=1 AND name='揭阳市';
UPDATE sites SET sort_order=90 WHERE level=1 AND name='湖北省';

UPDATE sites s JOIN sites p ON s.parent_id=p.id SET s.sort_order=CASE s.name WHEN '番禺区' THEN 10 WHEN '海珠区' THEN 20 WHEN '白云区' THEN 30 WHEN '南沙区' THEN 40 WHEN '天河区' THEN 50 WHEN '增城区' THEN 60 WHEN '花都区' THEN 70 ELSE s.sort_order END WHERE p.level=1 AND p.name='广州市' AND s.level=2;
UPDATE sites s JOIN sites p ON s.parent_id=p.id SET s.sort_order=CASE s.name WHEN '南康区' THEN 10 WHEN '赣县区' THEN 20 WHEN '章贡区' THEN 30 WHEN '于都县' THEN 40 WHEN '兴国县' THEN 50 WHEN '信丰县' THEN 60 ELSE s.sort_order END WHERE p.level=1 AND p.name='赣州市' AND s.level=2;
UPDATE sites c JOIN sites p ON c.parent_id=p.id SET c.sort_order=CASE c.name WHEN '大石' THEN 10 WHEN '南村' THEN 20 WHEN '南浦' THEN 30 WHEN '石基' THEN 40 WHEN '化龙' THEN 50 ELSE c.sort_order END WHERE p.level=2 AND p.name='番禺区' AND c.level=3;
UPDATE sites s JOIN sites p ON s.parent_id=p.id SET s.sort_order=CASE s.name WHEN '武汉市' THEN 10 WHEN '黄冈市' THEN 20 WHEN '孝感市' THEN 30 WHEN '潜江市' THEN 40 WHEN '天门市' THEN 50 WHEN '仙桃市' THEN 60 WHEN '荆州市' THEN 70 WHEN '宜昌市' THEN 80 ELSE s.sort_order END WHERE p.level=1 AND p.name='湖北省' AND s.level=2;
