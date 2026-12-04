CREATE TABLE wallets (
  user_id BIGINT PRIMARY KEY,
  balance_coins BIGINT NOT NULL DEFAULT 0,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_wallet_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT ck_wallet_balance CHECK(balance_coins >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE wallet_recharge_orders (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(64) NOT NULL UNIQUE,
  user_id BIGINT NOT NULL,
  coins BIGINT NOT NULL,
  amount_fen BIGINT NOT NULL,
  status VARCHAR(24) NOT NULL,
  payment_mode VARCHAR(24) NOT NULL,
  idempotency_key VARCHAR(96) NOT NULL UNIQUE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  paid_at DATETIME(3) NULL,
  CONSTRAINT fk_wallet_order_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT ck_wallet_order_coins CHECK(coins > 0),
  CONSTRAINT ck_wallet_order_amount CHECK(amount_fen > 0),
  INDEX idx_wallet_order_user(user_id,created_at),
  INDEX idx_wallet_order_status(status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE wallet_transactions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  transaction_type VARCHAR(24) NOT NULL,
  amount_coins BIGINT NOT NULL,
  balance_after BIGINT NOT NULL,
  order_no VARCHAR(64) NULL,
  remark VARCHAR(200) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_wallet_tx_user FOREIGN KEY(user_id) REFERENCES users(id),
  INDEX idx_wallet_tx_user(user_id,created_at,id),
  UNIQUE KEY uk_wallet_tx_order_type(order_no,transaction_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE wallet_payment_notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(64) NOT NULL,
  notification_id VARCHAR(128) NOT NULL UNIQUE,
  success BOOLEAN NOT NULL,
  received_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  INDEX idx_wallet_notification_order(order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
