-- SmartHealthPlatform MySQL 8.0 Schema (Database: yyj_med)
-- 遵循宪章 C-01 ~ C-07：敏感字段加密存储、双授权流转、全流程留痕

CREATE DATABASE IF NOT EXISTS yyj_med DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE yyj_med;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) UNIQUE,
    phone_encrypted VARCHAR(256) NOT NULL,
    phone_hash VARCHAR(64) NOT NULL UNIQUE,
    phone_masked VARCHAR(32) NOT NULL,
    password_hash VARCHAR(128),
    role VARCHAR(32) NOT NULL,
    department VARCHAR(64),
    real_name_encrypted VARCHAR(256),
    real_name_masked VARCHAR(64),
    id_card_encrypted VARCHAR(256),
    id_card_hash VARCHAR(64),
    id_card_masked VARCHAR(32),
    verified TINYINT(1) NOT NULL DEFAULT 0,
    verify_fail_count INT NOT NULL DEFAULT 0,
    verify_locked_until DATETIME NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    frozen_until DATETIME NULL,
    no_show_count INT NOT NULL DEFAULT 0,
    booking_locked_until DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_users_id_card_hash (id_card_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS whitelist_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    entry_type VARCHAR(16) NOT NULL,
    target_role VARCHAR(32) NOT NULL,
    real_name_encrypted VARCHAR(256) NOT NULL,
    real_name_masked VARCHAR(64) NOT NULL,
    id_card_hash VARCHAR(64) NOT NULL,
    license_no VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    first_reviewer_id BIGINT NULL,
    second_reviewer_id BIGINT NULL,
    review_comment VARCHAR(256),
    frozen_until DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_wl_id_hash (id_card_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS schedule_slots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    doctor_id BIGINT NOT NULL,
    doctor_name VARCHAR(64) NOT NULL,
    department VARCHAR(64) NOT NULL,
    slot_date DATE NOT NULL,
    time_period VARCHAR(32) NOT NULL,
    start_time DATETIME NOT NULL,
    total_quota INT NOT NULL,
    remaining_quota INT NOT NULL,
    fee DECIMAL(10,2) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS appointments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    appointment_no VARCHAR(64) NOT NULL UNIQUE,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    slot_id BIGINT NOT NULL,
    department VARCHAR(64) NOT NULL,
    visit_time DATETIME NOT NULL,
    fee DECIMAL(10,2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    paid_at DATETIME NULL,
    cancel_reason VARCHAR(256),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS consultations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    appointment_id BIGINT NOT NULL UNIQUE,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    chief_complaint VARCHAR(1000) NOT NULL,
    medical_history VARCHAR(1000),
    allergy_history VARCHAR(500),
    attachment_urls VARCHAR(1000),
    pre_triage_summary VARCHAR(1500),
    clinical_conclusion VARCHAR(1500),
    status VARCHAR(32) NOT NULL,
    reject_reason VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS consultation_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    consultation_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    sender_role VARCHAR(32) NOT NULL,
    content VARCHAR(2000) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS drugs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drug_code VARCHAR(64) NOT NULL UNIQUE,
    drug_name VARCHAR(128) NOT NULL,
    specification VARCHAR(128) NOT NULL,
    category VARCHAR(32) NOT NULL,
    online_transfer_allowed TINYINT(1) NOT NULL DEFAULT 1,
    max_daily_dose INT NOT NULL DEFAULT 3,
    active_ingredient VARCHAR(128) NOT NULL,
    allergy_tag VARCHAR(64)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS prescriptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rx_no VARCHAR(64) NOT NULL UNIQUE,
    consultation_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    diagnosis VARCHAR(500) NOT NULL,
    doctor_confirmed TINYINT(1) NOT NULL DEFAULT 0,
    doctor_signature VARCHAR(128),
    pharmacist_id BIGINT NULL,
    pharmacist_comment VARCHAR(500),
    pharmacist_reviewed_at DATETIME NULL,
    rx_code VARCHAR(64) UNIQUE,
    rx_signature VARCHAR(128),
    watermark_text VARCHAR(256),
    status VARCHAR(32) NOT NULL,
    expires_at DATETIME NULL,
    dispensed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS prescription_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    prescription_id BIGINT NOT NULL,
    drug_code VARCHAR(64) NOT NULL,
    drug_name VARCHAR(128) NOT NULL,
    specification VARCHAR(128) NOT NULL,
    dosage VARCHAR(128) NOT NULL,
    daily_dose INT NOT NULL DEFAULT 1,
    frequency VARCHAR(64) NOT NULL,
    days INT NOT NULL DEFAULT 3,
    quantity INT NOT NULL DEFAULT 1,
    expected_trace_code VARCHAR(64) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS prescription_verifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    prescription_id BIGINT NULL,
    rx_code VARCHAR(64) NOT NULL,
    pharmacy_staff_id BIGINT NOT NULL,
    verified_passed TINYINT(1) NOT NULL,
    failure_reason VARCHAR(64),
    submitted_trace_codes VARCHAR(1000),
    verified_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_consultation_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    consultation_id BIGINT NULL,
    session_id VARCHAR(64) NOT NULL,
    scene VARCHAR(32) NOT NULL,
    round_no INT NOT NULL DEFAULT 1,
    masked_prompt LONGTEXT NOT NULL,
    ai_response LONGTEXT NOT NULL,
    intercepted TINYINT(1) NOT NULL DEFAULT 0,
    intercept_reason VARCHAR(256),
    disclaimer_accepted TINYINT(1) NOT NULL DEFAULT 1,
    model_used VARCHAR(64) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS rx_compliance_audits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    prescription_id BIGINT NULL,
    consultation_id BIGINT NULL,
    operator_id BIGINT NOT NULL,
    operator_role VARCHAR(32) NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    hard_blocked TINYINT(1) NOT NULL DEFAULT 0,
    findings_json LONGTEXT NOT NULL,
    ai_comment LONGTEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NULL,
    actor_role VARCHAR(32) NOT NULL,
    action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(64),
    masked_detail VARCHAR(1000) NOT NULL,
    result VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
