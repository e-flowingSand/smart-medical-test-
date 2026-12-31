# Requirements Checklist: 006-ai-clinical-decision

- [x] CHK001 仅执业医生可调用，非医生角色返回 403（C-02）
- [x] CHK002 输出必须结构化且逐条标注 `evidenceSources` 依据来源（FR-010）
- [x] CHK003 医生确认前绝对禁止写入正式处方表（C-01）
- [x] CHK004 上游脱敏与留痕完备，无遗留 `[待确认]`（C-05 / C-06）
