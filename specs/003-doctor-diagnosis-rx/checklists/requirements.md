# Requirements Checklist: 003-doctor-diagnosis-rx

- [x] CHK001 接诊、无用药结诊、拒诊、线下转诊全部留痕（FR-009）
- [x] CHK002 电子处方必须由医生人工确认（`doctorConfirmed=true`）并附电子签名（C-01 / FR-011）
- [x] CHK003 四类禁流转药品（麻/精/特殊复方/冷藏）硬性拦截不可线上流转（C-07）
- [x] CHK004 医生开方后进入 `PENDING_PHARMACIST`，绝不跳过药师审核（C-01）
- [x] CHK005 `spec.md` 无遗留 `[待确认]`
