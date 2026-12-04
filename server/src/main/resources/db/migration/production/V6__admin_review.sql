CREATE TABLE admin_users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(16) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
  last_login_at DATETIME(3) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_reviews (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  post_id BIGINT NOT NULL,
  revision_id BIGINT NULL,
  admin_id BIGINT NOT NULL,
  action_type VARCHAR(24) NOT NULL,
  reason_code VARCHAR(16) NULL,
  note VARCHAR(500) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_review_post FOREIGN KEY(post_id) REFERENCES posts(id),
  CONSTRAINT fk_review_admin FOREIGN KEY(admin_id) REFERENCES admin_users(id),
  INDEX idx_post_review_post(post_id, created_at),
  INDEX idx_post_review_admin(admin_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_appeals (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  post_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  reason VARCHAR(1000) NOT NULL,
  evidence_json JSON NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
  admin_id BIGINT NULL,
  handle_result VARCHAR(500) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  handled_at DATETIME(3) NULL,
  CONSTRAINT fk_appeal_post FOREIGN KEY(post_id) REFERENCES posts(id),
  CONSTRAINT fk_appeal_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_appeal_admin FOREIGN KEY(admin_id) REFERENCES admin_users(id),
  INDEX idx_post_appeal_status(status, created_at),
  INDEX idx_post_appeal_post(post_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_spot_checks (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  post_id BIGINT NOT NULL,
  admin_id BIGINT NOT NULL,
  check_result VARCHAR(16) NOT NULL,
  note VARCHAR(500) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_spot_post FOREIGN KEY(post_id) REFERENCES posts(id),
  CONSTRAINT fk_spot_admin FOREIGN KEY(admin_id) REFERENCES admin_users(id),
  INDEX idx_spot_check_post(post_id, created_at),
  INDEX idx_spot_check_admin(admin_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE reports ADD COLUMN handled_by BIGINT NULL;
ALTER TABLE reports ADD COLUMN handle_result VARCHAR(500) NULL;
