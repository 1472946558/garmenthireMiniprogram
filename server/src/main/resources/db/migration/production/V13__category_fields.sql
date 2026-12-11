CREATE TABLE category_fields (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  category_id BIGINT NOT NULL,
  field_key VARCHAR(40) NOT NULL,
  label VARCHAR(40) NOT NULL,
  field_type VARCHAR(16) NOT NULL DEFAULT 'TEXT',
  required TINYINT(1) NOT NULL DEFAULT 0,
  placeholder VARCHAR(120) NULL,
  options_json VARCHAR(1000) NULL,
  sort_order INT NOT NULL DEFAULT 0,
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NULL,
  CONSTRAINT fk_category_field_category FOREIGN KEY(category_id) REFERENCES categories(id),
  UNIQUE KEY uk_category_field_key(category_id, field_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'jobPosition','招聘职位','TEXT',FALSE,'如：平车工、裁床工',NULL,10,TRUE FROM categories WHERE code='RECRUIT';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'jobCount','招聘人数','NUMBER',FALSE,'选填',NULL,20,TRUE FROM categories WHERE code='RECRUIT';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'salary','工资待遇','TEXT',FALSE,'如：计件/计时/面议',NULL,30,TRUE FROM categories WHERE code='RECRUIT';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'transferType','转让类型','TEXT',FALSE,'如：整店转让/设备转让',NULL,10,TRUE FROM categories WHERE code='RENT_TRANSFER';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'area','面积','TEXT',FALSE,'选填',NULL,20,TRUE FROM categories WHERE code='RENT_TRANSFER';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'price','价格','TEXT',FALSE,'选填',NULL,30,TRUE FROM categories WHERE code='RENT_TRANSFER';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'garmentType','外发品类','TEXT',FALSE,'如：针织/梭织/网纱',NULL,10,TRUE FROM categories WHERE code='OUTSOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'process','加工工序','TEXT',FALSE,'选填',NULL,20,TRUE FROM categories WHERE code='OUTSOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'quantity','加工数量','TEXT',FALSE,'选填',NULL,30,TRUE FROM categories WHERE code='OUTSOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'unitPrice','加工单价','TEXT',FALSE,'选填',NULL,40,TRUE FROM categories WHERE code='OUTSOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'deliveryDate','交货时间','TEXT',FALSE,'选填',NULL,50,TRUE FROM categories WHERE code='OUTSOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'sourceType','货源品类','TEXT',FALSE,'可填写',NULL,10,TRUE FROM categories WHERE code='SOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'demandQuantity','需求数量','TEXT',FALSE,'选填',NULL,20,TRUE FROM categories WHERE code='SOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'priceRequirement','价格要求','TEXT',FALSE,'选填',NULL,30,TRUE FROM categories WHERE code='SOURCE';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'resumeName','姓名/公开称呼','TEXT',FALSE,'姓名或公开称呼',NULL,10,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'age','年龄','NUMBER',FALSE,'选填',NULL,20,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'gender','性别','SELECT',FALSE,'请选择','["男","女","不公开"]',30,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'jobSeeking','求职工种','TEXT',FALSE,'如：裁缝/平车工',NULL,40,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'expectedLocation','期望地点','TEXT',FALSE,'如：广州增城',NULL,50,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'experience','工作经验','TEXT',FALSE,'选填',NULL,60,TRUE FROM categories WHERE code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'merchantName','商家名称','TEXT',FALSE,'请输入商家名称',NULL,10,TRUE FROM categories WHERE code='PROMOTION';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT id,'service','经营服务','TEXT',FALSE,'主营产品或经营服务',NULL,20,TRUE FROM categories WHERE code='PROMOTION';
