CREATE TABLE merchant_accounts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  phone VARCHAR(20) NOT NULL,
  name VARCHAR(80) NOT NULL,
  role VARCHAR(24) NOT NULL DEFAULT 'OWNER',
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_merchant_phone(phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO merchant_accounts(phone,name,role,enabled) VALUES ('17771276945','商家老板','OWNER',TRUE);
INSERT INTO merchant_accounts(phone,name,role,enabled) VALUES ('15118831785','老板','OWNER',TRUE);
