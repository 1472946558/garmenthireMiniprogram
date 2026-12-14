UPDATE posts SET site_id=(SELECT parent_id FROM sites s WHERE s.id=posts.site_id)
WHERE site_id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE c.level=2 AND p.parent_id=10000
);

UPDATE post_revisions SET site_id=(SELECT parent_id FROM sites s WHERE s.id=post_revisions.site_id)
WHERE site_id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE c.level=2 AND p.parent_id=10000
);

UPDATE sites SET enabled=FALSE
WHERE level=2 AND id IN (
  SELECT c.id FROM sites c JOIN sites p ON c.parent_id=p.id
  WHERE p.parent_id=10000
);
