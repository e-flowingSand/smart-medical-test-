# AtomGit PR、Webhook 与 CI/CD 流水线配置指南

本文件对应操作手册第 8 章及任务书「部署运行（6 分）」评分项，记录仓库托管、PR 规范、Webhook 配置与 4 段式流水线落地步骤。

## 1. 分支与 PR 规范（宪章 C-03）
- 严禁直接向 `main` 强推未经测试的代码，每个功能在独立分支（如 `feature/001-account-auth`）演进，规约（`specs/*`）与代码同分支提交。
- Commit Message 格式：`feat(001-account-auth): implement whitelist verification and unit tests`。
- 创建 Pull Request 时标题须写明功能与对应规约路径，例如：`feat: 账号与认证模块（specs/001-account-auth）`。

## 2. Webhook（PR Hook）配置步骤
1. 进入 AtomGit 私有仓库 `SmartHealthPlatform` → 左侧「设置」→「Webhook」。
2. 点击「添加 Webhook」：
   - **URL**：填写 CI/部署服务接收地址（如 `https://<ci-host>/hooks/atomgit`）
   - **Secret Token**：通过平台 Secret 配置，**严禁明文写入代码仓**
   - **触发事件**：勾选 `Pull Request 事件` 与 `Push 事件`
3. 保存后发送一次测试推送，确认返回 HTTP `200` 并**截图保存至 `logs/cicd/webhook-config.png`**。

## 3. 四段式 CI/CD 流水线（详见 `.atomgit/workflows/ci-cd.yml`）
| 阶段 | 执行内容 | 失败策略 |
| :--- | :--- | :--- |
| **1. 安全与构建** | 敏感密钥静态扫描 + `mvn clean compile` + `npm run build` | 发现明文密钥或编译失败立即阻断 PR 合并 |
| **2. 测试与覆盖率门禁** | `mvn test jacoco:report`（行覆盖率 ≥80%）+ `npm run test` | 任一用例失败或覆盖率 <80% 阻断合并 |
| **3. 自动化部署与回滚** | 仅 `main` 合并后触发，从平台 Secret 注入 `DB_PASSWORD`/`JWT_SECRET`/`DEEPSEEK_API_KEY`，启动后探测 `/api/health` | 健康检查失败自动回滚至上一个成功版本 |
| **4. PR 通知** | 将构建、测试与覆盖率结果回写至 PR 评论区 | 始终执行，留存审计记录 |
