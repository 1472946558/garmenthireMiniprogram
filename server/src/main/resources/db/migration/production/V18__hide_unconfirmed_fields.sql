UPDATE category_fields SET enabled=FALSE
WHERE field_key IN ('transferType','area','price')
  AND category_id=(SELECT id FROM categories WHERE code='RENT_TRANSFER');

UPDATE category_fields SET enabled=FALSE
WHERE field_key IN ('demandQuantity','priceRequirement')
  AND category_id=(SELECT id FROM categories WHERE code='SOURCE');
