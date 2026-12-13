UPDATE sites SET sort_order=10 WHERE level=1 AND name='广州市';
UPDATE sites SET sort_order=20 WHERE level=1 AND name='赣州市';
UPDATE sites SET sort_order=30 WHERE level=1 AND name='佛山市';
UPDATE sites SET sort_order=40 WHERE level=1 AND name='中山市';
UPDATE sites SET sort_order=50 WHERE level=1 AND name='东莞市';
UPDATE sites SET sort_order=60 WHERE level=1 AND name='清远市';
UPDATE sites SET sort_order=70 WHERE level=1 AND name='肇庆市';
UPDATE sites SET sort_order=80 WHERE level=1 AND name='揭阳市';
UPDATE sites SET sort_order=90 WHERE level=1 AND name='湖北省';

-- 广州、赣州、番禺、湖北原有子站点顺序与业务给定顺序一致，显式修正防止历史数据漂移。
UPDATE sites SET sort_order=10 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='番禺区';
UPDATE sites SET sort_order=20 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='海珠区';
UPDATE sites SET sort_order=30 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='白云区';
UPDATE sites SET sort_order=40 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='南沙区';
UPDATE sites SET sort_order=50 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='天河区';
UPDATE sites SET sort_order=60 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='增城区';
UPDATE sites SET sort_order=70 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='广州市') AND name='花都区';

UPDATE sites SET sort_order=10 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='南康区';
UPDATE sites SET sort_order=20 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='赣县区';
UPDATE sites SET sort_order=30 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='章贡区';
UPDATE sites SET sort_order=40 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='于都县';
UPDATE sites SET sort_order=50 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='兴国县';
UPDATE sites SET sort_order=60 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='赣州市') AND name='信丰县';

UPDATE sites SET sort_order=10 WHERE level=3 AND parent_id=(SELECT id FROM sites WHERE level=2 AND name='番禺区') AND name='大石';
UPDATE sites SET sort_order=20 WHERE level=3 AND parent_id=(SELECT id FROM sites WHERE level=2 AND name='番禺区') AND name='南村';
UPDATE sites SET sort_order=30 WHERE level=3 AND parent_id=(SELECT id FROM sites WHERE level=2 AND name='番禺区') AND name='南浦';
UPDATE sites SET sort_order=40 WHERE level=3 AND parent_id=(SELECT id FROM sites WHERE level=2 AND name='番禺区') AND name='石基';
UPDATE sites SET sort_order=50 WHERE level=3 AND parent_id=(SELECT id FROM sites WHERE level=2 AND name='番禺区') AND name='化龙';

UPDATE sites SET sort_order=10 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='武汉市';
UPDATE sites SET sort_order=20 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='黄冈市';
UPDATE sites SET sort_order=30 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='孝感市';
UPDATE sites SET sort_order=40 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='潜江市';
UPDATE sites SET sort_order=50 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='天门市';
UPDATE sites SET sort_order=60 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='仙桃市';
UPDATE sites SET sort_order=70 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='荆州市';
UPDATE sites SET sort_order=80 WHERE level=2 AND parent_id=(SELECT id FROM sites WHERE level=1 AND name='湖北省') AND name='宜昌市';
