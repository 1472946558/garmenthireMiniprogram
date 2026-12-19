-- 简历库按客户参考图调整字段顺序与展示名称，并补齐籍贯、期望薪资。
UPDATE category_fields SET label='姓名', sort_order=10
WHERE field_key='resumeName' AND category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE category_fields SET sort_order=20
WHERE field_key='gender' AND category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE category_fields SET sort_order=30
WHERE field_key='age' AND category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE category_fields SET label='意向岗位', placeholder='如：平车、裁床师傅', sort_order=40
WHERE field_key='jobSeeking' AND category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE category_fields SET sort_order=70
WHERE field_key='expectedLocation' AND category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE category_fields SET sort_order=80
WHERE field_key='experience' AND category_id=(SELECT id FROM categories WHERE code='RESUME');

INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT c.id,'nativePlace','籍贯','TEXT',FALSE,'如：广东省广州市',NULL,50,TRUE FROM categories c WHERE c.code='RESUME';
INSERT INTO category_fields(category_id,field_key,label,field_type,required,placeholder,options_json,sort_order,enabled)
SELECT c.id,'expectedSalary','期望薪资','TEXT',FALSE,'如：9000-10000',NULL,60,TRUE FROM categories c WHERE c.code='RESUME';

-- 客户确认删除：出租/转让不显示转让类型字段，商业推广删除商家名称和经营服务，裁片外发删除加工工序。
UPDATE category_fields SET enabled=FALSE
WHERE field_key IN ('transferType','area','price')
  AND category_id=(SELECT id FROM categories WHERE code='RENT_TRANSFER');
UPDATE category_fields SET enabled=FALSE
WHERE field_key IN ('merchantName','service')
  AND category_id=(SELECT id FROM categories WHERE code='PROMOTION');
UPDATE category_fields SET enabled=FALSE
WHERE field_key='process'
  AND category_id=(SELECT id FROM categories WHERE code='OUTSOURCE');

-- 简历库不需要详细地址，历史数据也不再保留该字段。
UPDATE posts SET address_text=NULL
WHERE category_id=(SELECT id FROM categories WHERE code='RESUME');
UPDATE post_revisions SET address_text=NULL
WHERE category_id=(SELECT id FROM categories WHERE code='RESUME');
