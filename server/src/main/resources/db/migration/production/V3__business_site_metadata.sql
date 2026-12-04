ALTER TABLE sites
  ADD COLUMN official_name VARCHAR(120) NULL,
  ADD COLUMN site_code VARCHAR(80) NULL,
  ADD COLUMN administrative_code VARCHAR(32) NULL,
  ADD COLUMN geo_type VARCHAR(40) NULL,
  ADD COLUMN aliases VARCHAR(255) NULL,
  ADD COLUMN source_url VARCHAR(255) NULL,
  ADD COLUMN is_featured BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX uk_site_code ON sites(site_code);
CREATE INDEX idx_site_business_tree ON sites(parent_id, level, enabled, is_featured, sort_order);

INSERT INTO sites(id,parent_id,level,name,official_name,site_code,geo_type,aliases,sort_order,enabled,is_featured)
VALUES
(1001,2,3,'赤岗','赤岗街道','GZ-HZ-CHIGANG','街道',NULL,10,TRUE,FALSE),(1002,2,3,'新港','新港街道','GZ-HZ-XINGANG','街道',NULL,20,TRUE,FALSE),(1003,2,3,'昌岗','昌岗街道','GZ-HZ-CHANGGANG','街道',NULL,30,TRUE,FALSE),(1004,2,3,'江南中','江南中街道','GZ-HZ-JIANGNANZHONG','街道',NULL,40,TRUE,FALSE),(1005,2,3,'滨江','滨江街道','GZ-HZ-BINJIANG','街道',NULL,50,TRUE,FALSE),(1006,2,3,'素社','素社街道','GZ-HZ-SUSHE','街道',NULL,60,TRUE,FALSE),(1007,2,3,'海幢','海幢街道','GZ-HZ-HAIZHUANG','街道',NULL,70,TRUE,FALSE),(1008,2,3,'南华西','南华西街道','GZ-HZ-NANHUAXI','街道',NULL,80,TRUE,FALSE),(1009,2,3,'龙凤','龙凤街道','GZ-HZ-LONGFENG','街道',NULL,90,TRUE,FALSE),(1010,2,3,'沙园','沙园街道','GZ-HZ-SHAYUAN','街道',NULL,100,TRUE,FALSE),(1011,2,3,'南石头','南石头街道','GZ-HZ-NANSHITOU','街道',NULL,110,TRUE,FALSE),(1012,2,3,'凤阳','凤阳街道','GZ-HZ-FENGYANG','街道',NULL,120,TRUE,TRUE),(1013,2,3,'瑞宝','瑞宝街道','GZ-HZ-RUIBAO','街道',NULL,130,TRUE,FALSE),(1014,2,3,'江海','江海街道','GZ-HZ-JIANGHAI','街道',NULL,140,TRUE,FALSE),(1015,2,3,'琶洲','琶洲街道','GZ-HZ-PAZHOU','街道',NULL,150,TRUE,FALSE),(1016,2,3,'南洲','南洲街道','GZ-HZ-NANZHOU','街道',NULL,160,TRUE,FALSE),(1017,2,3,'华洲','华洲街道','GZ-HZ-HUAZHOU','街道',NULL,170,TRUE,FALSE),(1018,2,3,'官洲','官洲街道','GZ-HZ-GUANZHOU','街道',NULL,180,TRUE,FALSE),(1019,2,3,'康乐','康乐产业片区','GZ-HZ-KANGLE','产业片区','凤阳,康乐村',190,TRUE,TRUE),(1020,2,3,'鹭江','鹭江产业片区','GZ-HZ-LUJIANG','产业片区','凤阳,鹭江村',200,TRUE,TRUE),(1021,2,3,'中大纺织商圈','中大纺织商圈','GZ-HZ-ZHONGDA-TEXTILE','产业片区','中大布匹市场',210,TRUE,TRUE),
(1031,3,3,'南村','南村镇','GZ-PY-NANCUN','镇',NULL,10,TRUE,TRUE),(1032,3,3,'大石','大石街道','GZ-PY-DASHI','街道',NULL,20,TRUE,TRUE),(1033,3,3,'石基','石碁镇','GZ-PY-SHIQI','镇','石碁',30,TRUE,TRUE),(1034,3,3,'南浦','南浦片区','GZ-PY-NANPU','产业片区','洛浦',40,TRUE,TRUE),(1035,3,3,'新桥','新桥村','GZ-PY-XINQIAO','村',NULL,50,TRUE,TRUE),(1036,3,3,'化龙','化龙镇','GZ-PY-HUALONG','镇',NULL,60,TRUE,TRUE),
(1041,33,3,'罗冲围','罗冲围片区','GZ-BY-LUOCHONGWEI','产业片区',NULL,10,TRUE,TRUE),(1042,33,3,'鹤边','鹤边街道','GZ-BY-HEBIAN','社区',NULL,20,TRUE,TRUE),(1043,33,3,'环滘','环滘片区','GZ-BY-HUANJIAO','社区','环窖',30,TRUE,TRUE),(1044,33,3,'棠溪','棠溪街道','GZ-BY-TANGXI','社区',NULL,40,TRUE,TRUE),(1045,33,3,'夏茅','夏茅片区','GZ-BY-XIAMAO','社区',NULL,50,TRUE,TRUE),(1046,33,3,'新市','新市街道','GZ-BY-XINSHI','街道',NULL,60,TRUE,TRUE),(1047,33,3,'榕溪','榕溪片区','GZ-BY-RONGXI','社区',NULL,70,TRUE,TRUE)
ON DUPLICATE KEY UPDATE name=VALUES(name),official_name=VALUES(official_name),site_code=VALUES(site_code),geo_type=VALUES(geo_type),aliases=VALUES(aliases),sort_order=VALUES(sort_order),enabled=VALUES(enabled),is_featured=VALUES(is_featured);
