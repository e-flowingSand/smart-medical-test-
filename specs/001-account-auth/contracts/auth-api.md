# API Contracts: 001-account-auth

| 接口 | 方法 | 鉴权角色 | 请求要点 | 响应要点 |
| :--- | :---: | :--- | :--- | :--- |
| `/api/auth/sms-code` | POST | 公开 | `{ phone }` | `{ maskedPhone, expiresInSeconds, demoCode }` |
| `/api/auth/patient-login` | POST | 公开 | `{ phone, code }` | `{ token, role, verified, user(脱敏) }` |
| `/api/auth/staff-login` | POST | 公开 | `{ username, password }` | `{ token, role, redirectPath, user(脱敏) }` |
| `/api/auth/verify-realname` | POST | `PATIENT` | `{ realName, idCard }` | `{ verified: true, realNameMasked, idCardMasked }` |
| `/api/auth/me` | GET | 登录态 | — | 当前用户脱敏档案 |
| `/api/admin/whitelist` | GET/POST | `ADMIN` | 查询或新增/导入白名单 | 白名单列表/新条目 |
| `/api/admin/whitelist/{id}/first-review` | POST | `ADMIN` | `{ approved, comment }` | `PENDING_SECOND` / `REVOKED` |
| `/api/admin/whitelist/{id}/second-review` | POST | `ADMIN` | `{ approved, comment }` | `APPROVED` / `REVOKED` |
| `/api/admin/whitelist/{id}/revoke` | POST | `ADMIN` | `{ violation, reason }` | `REVOKED` 或 `FROZEN`（+90天） |
