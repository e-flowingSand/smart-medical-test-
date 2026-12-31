# 每日阶段作业存档与本地待补截图清单（Day 1 ~ Day 4）

本项目全部文档、7 套 Spec Kit 规约工件、前后端完整源码、17 个自动化测试（覆盖率均 >80%）、真实 MySQL 8.0 + JMeter 5.6.3 压测报告及实习报告正文均已就绪。

以下仅剩**涉及你本人账号登录、图形界面操作或个人信息填写**的少量动作需要你本地补齐：

## 一、macOS 终端 PATH 永久生效（可选，便于随时运行检查点）
将以下三行追加到 `~/.zshrc` 后执行 `source ~/.zshrc`：
```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export PATH="/opt/homebrew/opt/openjdk@17/bin:/opt/homebrew/opt/mysql@8.0/bin:$HOME/.local/bin:$PATH"
export DEEPSEEK_API_KEY="你的真实DeepSeekKey"
```
并配置 Git 提交身份（替换为真实姓名与 AtomGit 注册邮箱）：
```bash
git config --global user.name "你的姓名"
git config --global user.email "你的邮箱"
```

## 二、GUI 软件安装与待补截图（存入 `logs/` 对应目录后贴入实习报告）
| 阶段 | 待完成操作 | 截图保存路径 |
| :--- | :--- | :--- |
| **Day 1 作业** | 1. 下载安装 CodeBuddy IDE（https://copilot.tencent.com/ide/）并微信登录、在「设置→模型」配置你的 DeepSeek 自定义模型（注意遮盖 API Key）<br>2. 下载安装 IntelliJ IDEA Community（https://www.jetbrains.com/idea/download/），配置 JDK 17 与 `backend/settings.xml` 并运行 Hello World<br>3. 终端截图 9 条 CLI 验证（可参考 `logs/env/20261230-cli-checkpoint.txt`） | `logs/env/cli-versions.png`<br>`logs/env/codebuddy-model.png`<br>`logs/env/idea-hello.png` |
| **Day 2 作业** | 1. 在 CodeBuddy IDE 中打开 `SmartHealthPlatform`，输入 `/speckit` 截图<br>2. 复制 `mcp.example.json` 为本地 `mcp.json`（已入 `.gitignore` 不会上传），填入本地密码/Key，在 CodeBuddy MCP 面板截图「已连接」与一次查库/查分支调用<br>3. 触发 `prototype-design` 与 `medical-compliance-check` 技能截图 | `logs/speckit/commands.png`<br>`logs/speckit/mcp-connected.png`<br>`logs/speckit/skills-run.png` |
| **Day 3 作业** | 1. 启动后端与前端（见下方启动命令）<br>2. 截取 `/api/health` 200、患者急诊拦截、医生开方+合规审查、药师审方、药店扫码验真与 DeepSeek 真实对话截图 | `logs/runtime/health-200.png`<br>`logs/runtime/main-flow.png`<br>`logs/runtime/deepseek-chat.png` |
| **Day 4 作业** | 1. 注册 AtomGit（https://atomgit.com/）并创建私有仓库 `SmartHealthPlatform`，执行 `git remote add origin ... && git push -u origin main`<br>2. 推送一个功能分支创建 PR，按 `docs/CICD部署与Webhook配置说明.md` 配置 Webhook 并截图<br>3. 截取 `reports/jacoco/index.html` 与 `reports/perf-html/index.html` 浏览器图<br>4. 将 `deliverables/实习报告_模板与正文.md` 转为 Word（`.docx`）补全封面学号姓名并插入上述图号，18:00 前提交电子版与纸质版 | `logs/cicd/atomgit-repo.png`<br>`logs/cicd/pr-webhook.png`<br>`deliverables/实习报告_学号_姓名.docx` |

## 三、一键启动前后端演示命令
```bash
# 终端 1：启动后端（自动连接本地 MySQL 8.0 yyj_med，密钥从环境变量读取）
cd /Users/a22343/antigravity/vibecoding实训/SmartHealthPlatform/backend
JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
  java -jar target/smart-health-backend-1.0.0.jar

# 终端 2：启动前端（访问 http://localhost:5173）
cd /Users/a22343/antigravity/vibecoding实训/SmartHealthPlatform/frontend
npm run dev
```
