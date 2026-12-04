ALTER TABLE posts ADD COLUMN images_json VARCHAR(4000) DEFAULT '[]';
ALTER TABLE posts ADD COLUMN video_url VARCHAR(500);
ALTER TABLE posts ADD COLUMN content_format VARCHAR(16) DEFAULT 'PLAIN';
ALTER TABLE posts ADD COLUMN expire_at TIMESTAMP;
ALTER TABLE post_revisions ADD COLUMN video_url VARCHAR(500);
ALTER TABLE post_revisions ADD COLUMN content_format VARCHAR(16) DEFAULT 'PLAIN';

UPDATE posts SET expire_at = DATEADD('DAY', 30, COALESCE(published_at, created_at)) WHERE expire_at IS NULL;
