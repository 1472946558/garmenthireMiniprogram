CREATE TABLE IF NOT EXISTS categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL UNIQUE, name VARCHAR(60) NOT NULL,
  sort_order INT NOT NULL, enabled BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS sites (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, parent_id BIGINT NULL, level TINYINT NOT NULL,
  name VARCHAR(80) NOT NULL, sort_order INT NOT NULL DEFAULT 0, enabled BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_site_parent FOREIGN KEY(parent_id) REFERENCES sites(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS posts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, category_id BIGINT NOT NULL, site_id BIGINT NOT NULL,
  title VARCHAR(60) NOT NULL, content TEXT NOT NULL, extra_data JSON NOT NULL,
  contact_name VARCHAR(30) NOT NULL, contact_phone VARCHAR(32), address_text VARCHAR(150),
  status VARCHAR(24) NOT NULL DEFAULT 'PUBLISHED', is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
  published_at DATETIME(3) NOT NULL, created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_post_category FOREIGN KEY(category_id) REFERENCES categories(id),
  CONSTRAINT fk_post_site FOREIGN KEY(site_id) REFERENCES sites(id),
  INDEX idx_post_feed(status,site_id,category_id,is_pinned,published_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO categories(code,name,sort_order) VALUES
 ('RECRUIT','招工',10),('RENT_TRANSFER','出租/转让',20),('OUTSOURCE','裁片外发',30),
 ('SOURCE','寻找货源',40),('RESUME','简历库',50),('PROMOTION','商业推广',60);
INSERT IGNORE INTO sites(id,parent_id,level,name,sort_order,enabled) VALUES
 (1,NULL,1,'广州市',10,TRUE),(2,1,2,'海珠区',10,TRUE),(3,1,2,'番禺区',20,TRUE),
 (4,2,3,'江南中',10,TRUE),(5,3,3,'南村',10,TRUE),(6,3,3,'大石',20,TRUE),(7,3,3,'石基',30,TRUE);
INSERT IGNORE INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1001,c.id,2,'广州海珠·外单连衣裙 / 套装厂','诚寻长期稳定客户，广州市场附近深浅梭附近。自有厂房，欢迎来厂看样核产能。接什么单、擅长的面料、主做网纱/雪纺/蕾丝，针梭织同样可接。',JSON_OBJECT('serviceType','服装加工','priceText','来样核价'),'陈师傅','13800000001','广州市海珠区江南中路','PUBLISHED',TRUE,UTC_TIMESTAMP(3),UTC_TIMESTAMP(3)
 FROM categories c WHERE c.code='PROMOTION';
INSERT IGNORE INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1002,c.id,5,'南村急招平车工','货源稳定，熟手优先，计件工资，多劳多得，包吃住可面议。',JSON_OBJECT('role','平车工','headcount',5,'payType','PIECE','payText','计件面议'),'李主管','13800000002','广州市番禺区南村','PUBLISHED',FALSE,DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 10 MINUTE),DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 10 MINUTE)
 FROM categories c WHERE c.code='RECRUIT';
INSERT IGNORE INTO posts(id,category_id,site_id,title,content,extra_data,contact_name,contact_phone,address_text,status,is_pinned,published_at,created_at)
 SELECT 1003,c.id,6,'大石找长期裁片外发合作','承接针织、梭织裁片外发，数量稳定，交期可协商，欢迎同行联系。',JSON_OBJECT('garmentType','针织衫','quantity',1000,'process','裁片'),'王小姐','13800000003','广州市番禺区大石','PUBLISHED',FALSE,DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 40 MINUTE),DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 40 MINUTE)
 FROM categories c WHERE c.code='OUTSOURCE';
