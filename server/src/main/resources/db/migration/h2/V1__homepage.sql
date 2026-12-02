CREATE TABLE categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL UNIQUE, name VARCHAR(60) NOT NULL,
  sort_order INT NOT NULL, enabled BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE sites (
  id BIGINT PRIMARY KEY, parent_id BIGINT NULL, level TINYINT NOT NULL,
  name VARCHAR(80) NOT NULL, sort_order INT NOT NULL DEFAULT 0, enabled BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE posts (
  id BIGINT PRIMARY KEY, category_id BIGINT NOT NULL, site_id BIGINT NOT NULL,
  title VARCHAR(60) NOT NULL, content VARCHAR(4000) NOT NULL, extra_data VARCHAR(2000) NOT NULL,
  contact_name VARCHAR(30) NOT NULL, contact_phone VARCHAR(32), address_text VARCHAR(150),
  status VARCHAR(24) NOT NULL DEFAULT 'PUBLISHED', is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
  published_at TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL
);
INSERT INTO categories(code,name,sort_order,enabled) VALUES
 ('RECRUIT','招工',10,TRUE),('RENT_TRANSFER','出租/转让',20,TRUE),('OUTSOURCE','裁片外发',30,TRUE),
 ('SOURCE','寻找货源',40,TRUE),('RESUME','简历库',50,TRUE),('PROMOTION','商业推广',60,TRUE);
INSERT INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (1,NULL,1,'广州市',10,TRUE),(2,1,2,'海珠区',10,TRUE),(3,1,2,'番禺区',20,TRUE),
 (4,2,3,'江南中',10,TRUE),(5,3,3,'南村',10,TRUE),(6,3,3,'大石',20,TRUE),(7,3,3,'石基',30,TRUE),
 (33,1,2,'白云区',30,TRUE),(34,1,2,'天河区',40,TRUE),(35,1,2,'南沙区',50,TRUE),(36,1,2,'黄埔区',60,TRUE),(37,1,2,'新塘镇',70,TRUE),(38,1,2,'石基镇',80,TRUE),
 (8,NULL,1,'佛山市',20,TRUE),(9,8,2,'南海区',10,TRUE),(10,8,2,'顺德区',20,TRUE),(11,8,2,'禅城区',30,TRUE),(12,8,2,'高明区',40,TRUE),(13,8,2,'三水区',50,TRUE),(14,8,2,'西樵镇',60,TRUE),
 (15,NULL,1,'东莞市',30,TRUE),(16,15,2,'常平镇',10,TRUE),(17,15,2,'虎门镇',20,TRUE),(18,15,2,'长安镇',30,TRUE),(19,15,2,'大朗镇',40,TRUE),
 (20,NULL,1,'中山市',40,TRUE),(21,20,2,'小榄镇',10,TRUE),(22,20,2,'沙溪镇',20,TRUE),(23,20,2,'大涌镇',30,TRUE),
 (24,NULL,1,'湖北省',50,TRUE),(25,24,2,'汉川',10,TRUE),(26,24,2,'武汉',20,TRUE),(27,24,2,'天门',30,TRUE),(28,24,2,'仙桃',40,TRUE),(29,24,2,'潜江',50,TRUE),(30,24,2,'荆州',60,TRUE),(31,24,2,'湖北',70,TRUE),
 (32,NULL,1,'测试站点',60,TRUE);
INSERT INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1001,c.id,2,'广州海珠·外单连衣裙 / 套装厂','诚寻长期稳定客户，广州市场附近。自有厂房，欢迎来厂看样核产能。接什么单、擅长的面料、主做网纱/雪纺/蕾丝，针梭织同样可接。','{"serviceType":"服装加工","priceText":"来样核价"}','陈师傅','13800000001','广州市海珠区江南中路','PUBLISHED',TRUE,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM categories c WHERE c.code='PROMOTION';
INSERT INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1002,c.id,5,'南村急招平车工','货源稳定，熟手优先，计件工资，多劳多得，包吃住可面议。','{"role":"平车工","headcount":5,"payType":"PIECE","payText":"计件面议"}','李主管','13800000002','广州市番禺区南村','PUBLISHED',FALSE,DATEADD('MINUTE',-10,CURRENT_TIMESTAMP),DATEADD('MINUTE',-10,CURRENT_TIMESTAMP) FROM categories c WHERE c.code='RECRUIT';
INSERT INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1003,c.id,6,'大石找长期裁片外发合作','承接针织、梭织裁片外发，数量稳定，交期可协商，欢迎同行联系。','{"garmentType":"针织衫","quantity":1000,"process":"裁片"}','王小姐','13800000003','广州市番禺区大石','PUBLISHED',FALSE,DATEADD('MINUTE',-40,CURRENT_TIMESTAMP),DATEADD('MINUTE',-40,CURRENT_TIMESTAMP) FROM categories c WHERE c.code='OUTSOURCE';
