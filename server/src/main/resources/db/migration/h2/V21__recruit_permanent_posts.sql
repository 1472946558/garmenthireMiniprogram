-- 招工永久有效：不再写入到期时间；其他分类仍保留 30 天有效期。
UPDATE posts SET expire_at=NULL
WHERE category_id=(SELECT id FROM categories WHERE code='RECRUIT');
