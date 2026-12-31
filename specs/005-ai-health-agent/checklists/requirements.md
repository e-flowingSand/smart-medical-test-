# Requirements Checklist: 005-ai-health-agent

- [x] CHK001 密钥仅从环境变量 `DEEPSEEK_API_KEY` 读取（C-05）
- [x] CHK002 传入 DeepSeek 前对姓名/身份证/手机号强制脱敏（C-05）
- [x] CHK003 每轮强制免责声明、5 次/天与 20 轮/次限额、急症与越界拦截完备（C-01 / C-07 / FR-015）
- [x] CHK004 对话与拦截全程留痕且具备超时降级方案（NFR-06）
- [x] CHK005 `spec.md` 无遗留 `[待确认]`
