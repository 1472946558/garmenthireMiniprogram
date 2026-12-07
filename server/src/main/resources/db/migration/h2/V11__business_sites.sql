-- Curated business coverage requested by the client (2026-12-07).
UPDATE sites SET sort_order = sort_order + 1000 WHERE parent_id IS NULL;
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (40,NULL,1,'清远市',50,TRUE),
 (41,NULL,1,'肇庆市',60,TRUE),
 (42,NULL,1,'揭阳市',70,TRUE),
 (43,NULL,1,'赣州市',90,TRUE);
UPDATE sites SET sort_order=10 WHERE id=1;
UPDATE sites SET sort_order=20 WHERE id=8;
UPDATE sites SET sort_order=30 WHERE id=20;
UPDATE sites SET sort_order=40 WHERE id=15;
UPDATE sites SET sort_order=50 WHERE id=40;
UPDATE sites SET sort_order=60 WHERE id=41;
UPDATE sites SET sort_order=70 WHERE id=42;
UPDATE sites SET sort_order=80 WHERE id=24;
UPDATE sites SET sort_order=90 WHERE id=43;
UPDATE sites SET enabled=FALSE WHERE id=32;

-- Guangzhou districts
UPDATE sites SET sort_order = sort_order + 1000 WHERE parent_id=1;
UPDATE sites SET enabled=FALSE WHERE id IN (36,37,38);
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (44,1,2,'增城区',60,TRUE),
 (45,1,2,'花都区',70,TRUE);
UPDATE sites SET sort_order=10 WHERE id=3;
UPDATE sites SET sort_order=20 WHERE id=2;
UPDATE sites SET sort_order=30 WHERE id=33;
UPDATE sites SET sort_order=40 WHERE id=35;
UPDATE sites SET sort_order=50 WHERE id=34;
UPDATE sites SET sort_order=60 WHERE id=44;
UPDATE sites SET sort_order=70 WHERE id=45;

-- Panyu towns (H2 seed uses 5/6/7, production uses 1031-1036)
UPDATE sites SET sort_order = sort_order + 1000 WHERE parent_id=3;
UPDATE sites SET enabled=FALSE WHERE id=1035;
UPDATE sites SET name='大石', sort_order=10 WHERE id=6;
UPDATE sites SET name='南村', sort_order=20 WHERE id=5;
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled)
 SELECT 1034,3,3,'南浦',30,TRUE WHERE NOT EXISTS (SELECT 1 FROM sites WHERE id=1034);
UPDATE sites SET name='石基', sort_order=40 WHERE id=7;
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled)
 SELECT 1036,3,3,'化龙',50,TRUE WHERE NOT EXISTS (SELECT 1 FROM sites WHERE id=1036);

-- Hubei cities
UPDATE sites SET sort_order = sort_order + 1000 WHERE parent_id=24;
UPDATE sites SET enabled=FALSE WHERE id IN (25,31);
UPDATE sites SET name='武汉市' WHERE id=26;
UPDATE sites SET name='天门市' WHERE id=27;
UPDATE sites SET name='仙桃市' WHERE id=28;
UPDATE sites SET name='潜江市' WHERE id=29;
UPDATE sites SET name='荆州市' WHERE id=30;
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (46,24,2,'黄冈市',20,TRUE),
 (47,24,2,'孝感市',30,TRUE),
 (48,24,2,'宜昌市',80,TRUE);
UPDATE sites SET sort_order=10 WHERE id=26;
UPDATE sites SET sort_order=20 WHERE id=46;
UPDATE sites SET sort_order=30 WHERE id=47;
UPDATE sites SET sort_order=40 WHERE id=29;
UPDATE sites SET sort_order=50 WHERE id=27;
UPDATE sites SET sort_order=60 WHERE id=28;
UPDATE sites SET sort_order=70 WHERE id=30;
UPDATE sites SET sort_order=80 WHERE id=48;

-- Ganzhou counties
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (49,43,2,'南康区',10,TRUE),
 (50,43,2,'赣县区',20,TRUE),
 (51,43,2,'章贡区',30,TRUE),
 (52,43,2,'于都县',40,TRUE),
 (53,43,2,'兴国县',50,TRUE),
 (54,43,2,'信丰县',60,TRUE);

-- Qingyuan / Zhaoqing / Jieyang: a city-level selectable entry
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (55,40,2,'全市',10,TRUE),
 (56,41,2,'全市',10,TRUE),
 (57,42,2,'全市',10,TRUE);
