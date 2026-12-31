# Data Model & API Contracts: 001-account-auth

## 核心表结构（MySQL 8.0 `yyj_med`）

### 1. `users`
| 字段 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | PK, AUTO_INCREMENT | 用户主键 |
| `username` | `VARCHAR(64)` | UNIQUE, NULLABLE | 医护/药师/管理员登录名 |
| `phone_encrypted` | `VARCHAR(256)` | NOT NULL | AES 加密手机号 |
| `phone_hash` | `VARCHAR(64)` | UNIQUE, NOT NULL | SHA-256 手机号哈希（检索防重复） |
| `phone_masked` | `VARCHAR(32)` | NOT NULL | 脱敏手机号（`138****8000`） |
| `password_hash` | `VARCHAR(128)` | NULLABLE | BCrypt 密码哈希 |
| `role` | `VARCHAR(32)` | NOT NULL | `PATIENT/DOCTOR/PHARMACIST/PHARMACY_STAFF/ADMIN` |
| `real_name_encrypted` | `VARCHAR(256)` | NULLABLE | AES 加密真实姓名 |
| `real_name_masked` | `VARCHAR(64)` | NULLABLE | 脱敏姓名（`张*`） |
| `id_card_encrypted` | `VARCHAR(256)` | NULLABLE | AES 加密身份证号 |
| `id_card_hash` | `VARCHAR(64)` | INDEX | SHA-256 身份证号哈希 |
| `id_card_masked` | `VARCHAR(32)` | NULLABLE | 脱敏身份证号 |
| `verified` | `TINYINT(1)` | DEFAULT 0 | 是否通过患者实名白名单双校验 |
| `verify_fail_count` | `INT` | DEFAULT 0 | 连续认证失败次数 |
| `verify_locked_until` | `DATETIME` | NULLABLE | 认证失败锁定截止时间 |
| `status` | `VARCHAR(32)` | DEFAULT 'ACTIVE' | `ACTIVE/REVOKED/FROZEN` |
| `frozen_until` | `DATETIME` | NULLABLE | 违规冻结 90 天截止时间 |
| `no_show_count` | `INT` | DEFAULT 0 | 爽约累计次数 |
| `booking_locked_until` | `DATETIME` | NULLABLE | 爽约 30 天锁定截止时间 |

### 2. `whitelist_entries`
| 字段 | 类型 | 说明 |
| :--- | :--- | :--- |
| `id` | `BIGINT PK` | 主键 |
| `entry_type` | `VARCHAR(16)` | `PATIENT` / `STAFF` |
| `target_role` | `VARCHAR(32)` | 目标角色 |
| `real_name_encrypted` / `real_name_masked` | `VARCHAR` | 姓名加密与脱敏 |
| `id_card_hash` | `VARCHAR(64)` | 身份证号哈希 |
| `license_no` | `VARCHAR(64)` | 医师/药师执业证号 |
| `status` | `VARCHAR(32)` | `PENDING_FIRST/PENDING_SECOND/APPROVED/REVOKED/FROZEN` |
| `first_reviewer_id` / `second_reviewer_id` | `BIGINT` | 初审与复审人 ID |
| `frozen_until` | `DATETIME` | 违规冻结截止时间 |

## API 契约摘要（`contracts/auth-api.md`）
- `POST /api/auth/sms-code` — 发送验证码（校验手机号正则，返回脱敏提示与演示期测试验证码）
- `POST /api/auth/patient-login` — 患者手机验证码注册/登录（返回 JWT + 脱敏用户信息）
- `POST /api/auth/staff-login` — 医护/药师/药店/管理员账密登录（校验双审状态与未冻结）
- `POST /api/auth/verify-realname` — 患者「姓名+身份证号」实名白名单双校验
- `GET /api/auth/me` — 获取当前登录用户脱敏信息
- `GET/POST /api/admin/whitelist` — 查询/导入白名单与提交专业人员申请
- `POST /api/admin/whitelist/{id}/first-review` — 管理员初审
- `POST /api/admin/whitelist/{id}/second-review` — 信息科负责人复审
- `POST /api/admin/whitelist/{id}/revoke` — 主动注销或违规移出（冻结 90 天）
