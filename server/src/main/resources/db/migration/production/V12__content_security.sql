ALTER TABLE posts ADD COLUMN security_status VARCHAR(24) NOT NULL DEFAULT 'UNKNOWN';
CREATE TABLE post_security_checks (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  post_id BIGINT NOT NULL,
  check_type VARCHAR(16) NOT NULL,
  media_url VARCHAR(500) NULL,
  trace_id VARCHAR(128) NULL,
  status VARCHAR(24) NOT NULL,
  suggest VARCHAR(24) NULL,
  label VARCHAR(64) NULL,
  detail_json JSON NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NULL,
  CONSTRAINT fk_security_post FOREIGN KEY(post_id) REFERENCES posts(id),
  INDEX idx_security_post(post_id, created_at),
  INDEX idx_security_trace(trace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
