CREATE DATABASE IF NOT EXISTS smartacademic CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE smartacademic;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(32) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(5) NOT NULL,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until BIGINT NOT NULL DEFAULT 0,
  created_at VARCHAR(40) NOT NULL,
  CONSTRAINT chk_role CHECK(role IN ('ADMIN','USER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS audit_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NULL,
  action VARCHAR(64) NOT NULL,
  occurred_at VARCHAR(40) NOT NULL,
  INDEX idx_audit_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bootstrap_lock (id INT PRIMARY KEY) ENGINE=InnoDB;
INSERT IGNORE INTO bootstrap_lock(id) VALUES (1);

-- 권한은 서버 전용 DB 계정에만 부여할 것. 실제 계정명/비밀번호로 직접 설정.
-- CREATE USER 'smartacademic_app'@'%' IDENTIFIED BY '강력한_비밀번호';
-- GRANT SELECT, INSERT, UPDATE, DELETE ON smartacademic.* TO 'smartacademic_app'@'%';
-- FLUSH PRIVILEGES;
