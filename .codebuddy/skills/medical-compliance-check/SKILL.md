---
name: medical-compliance-check
description: Audit specs, code, logs, and API contracts of the SmartHealthPlatform against medical ethics, privacy masking, dual-authorization, and secret hygiene rules (Constitution C-01 to C-07).
agent_created: true
---

# 医疗合规与隐私安全审查技能

在每次提交 PR、生成 Spec 或完成功能实现前调用本技能，按以下六项硬性清单逐条核查并输出结构化审查报告（通过/阻断及修复定位）：

1. **AI 辅助边界（C-01）**：核查所有 AI 导诊、健康咨询、病历摘要与处方建议接口及页面，确认：① 存在显著免责声明「仅供参考，以医生诊断为准」；② 急诊高危词（胸痛/意识模糊/大出血/呼吸困难/持续高热）触发强拦截；③ AI 输出无法绕过医生确认直接写入正式诊断或处方。
2. **双授权状态机（C-01 / C-07）**：核查电子处方流转状态机，确认必须经过「草稿 → 医生确认开方 → 执业药师审核通过 → 生成电子处方码 → 药店扫码验真核销」，且包含医生拒诊、药师驳回、过期（>72h）、作废、禁流转药品拦截等异常分支。
3. **白名单与 RBAC（C-02）**：核查患者实名认证必须校验「姓名 + 身份证号」与预置白名单一致，未认证用户访问问诊/挂号接口返回 403；四端角色（PATIENT / DOCTOR / PHARMACIST / PHARMACY_STAFF / ADMIN）越权访问全部拦截。
4. **隐私脱敏与加密（C-05）**：核查实体/DTO/日志中姓名、身份证号、手机号是否加密落库、脱敏返回、禁止日志明文打印。
5. **密钥零泄露（C-05）**：扫描代码、配置文件、测试与日志，确认无明文 `DEEPSEEK_API_KEY`、数据库密码、JWT Secret 或 AtomGit Token。
6. **五类证据完备性（C-03 / C-06）**：核查当前功能目录是否存在完整的 `spec.md`、`plan.md`、`tasks.md`、`checklists/`、对应源码及覆盖异常分支的单元测试。
