CREATE TABLE category_filter_groups (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  category_id BIGINT NOT NULL,
  code VARCHAR(40) NOT NULL,
  name VARCHAR(60) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_filter_group_category FOREIGN KEY(category_id) REFERENCES categories(id),
  CONSTRAINT uk_filter_group_category_code UNIQUE(category_id, code),
  INDEX idx_filter_group_category(category_id, enabled, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE category_filter_options (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  group_id BIGINT NOT NULL,
  code VARCHAR(40) NOT NULL,
  name VARCHAR(60) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_filter_option_group FOREIGN KEY(group_id) REFERENCES category_filter_groups(id),
  CONSTRAINT uk_filter_option_group_code UNIQUE(group_id, code),
  INDEX idx_filter_option_group(group_id, enabled, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_filter_relations (
  post_id BIGINT NOT NULL,
  option_id BIGINT NOT NULL,
  PRIMARY KEY(post_id, option_id),
  CONSTRAINT fk_post_filter_post FOREIGN KEY(post_id) REFERENCES posts(id),
  CONSTRAINT fk_post_filter_option FOREIGN KEY(option_id) REFERENCES category_filter_options(id),
  INDEX idx_post_filter_option(option_id, post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO category_filter_groups(category_id, code, name, sort_order)
SELECT id, 'JOB', '职位', 10 FROM categories WHERE code='RECRUIT';
INSERT IGNORE INTO category_filter_groups(category_id, code, name, sort_order)
SELECT id, 'GARMENT_TYPE', '外发', 10 FROM categories WHERE code='OUTSOURCE';
INSERT IGNORE INTO category_filter_groups(category_id, code, name, sort_order)
SELECT id, 'TRANSFER_TYPE', '转让', 10 FROM categories WHERE code='RENT_TRANSFER';

INSERT IGNORE INTO category_filter_options(group_id, code, name, sort_order)
SELECT g.id, v.code, v.name, v.sort_order FROM category_filter_groups g
JOIN (SELECT 'FLAT_MACHINE' code,'平车' name,10 sort_order UNION ALL SELECT 'CUTTING','裁床',20 UNION ALL SELECT 'IRONING','烫工',30 UNION ALL SELECT 'TAILING','尾部',40 UNION ALL SELECT 'SAMPLE','样衣',50 UNION ALL SELECT 'INSPECTION','查货',60 UNION ALL SELECT 'COVERSTITCH','冚车',70 UNION ALL SELECT 'OTHER','其他职位',80) v
WHERE g.code='JOB';
INSERT IGNORE INTO category_filter_options(group_id, code, name, sort_order)
SELECT g.id, v.code, v.name, v.sort_order FROM category_filter_groups g
JOIN (SELECT 'TSHIRT' code,'T恤' name,10 sort_order UNION ALL SELECT 'DENIM','牛仔',20 UNION ALL SELECT 'SHIRT','衬衫',30 UNION ALL SELECT 'TOP','上衣',40 UNION ALL SELECT 'COAT','外套',50 UNION ALL SELECT 'SKIRT','裙子',60 UNION ALL SELECT 'PANTS','裤子',70) v
WHERE g.code='GARMENT_TYPE';
INSERT IGNORE INTO category_filter_options(group_id, code, name, sort_order)
SELECT g.id, v.code, v.name, v.sort_order FROM category_filter_groups g
JOIN (SELECT 'FACTORY' code,'厂房转让' name,10 sort_order UNION ALL SELECT 'SHOP','店铺转让',20 UNION ALL SELECT 'GARMENT_FACTORY','制衣厂转让',30) v
WHERE g.code='TRANSFER_TYPE';
