# 实训环境搭建与开发排错记录

按《实习任务书》要求（「遇到问题先自行排错，保留排错记录」），如实记录本次实训在 macOS 环境配置、构建与测试阶段遇到的 5 个真实问题及排查解决过程。

| 序号 | 阶段 | 问题现象 | 根因分析 | 解决方案与验证结果 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | 环境安装 | Homebrew 直接安装 `openjdk@17`、`maven`、`mysql@8.0`、`jmeter` 长时间卡在下载瓶包阶段 | 默认从境外 `ghcr.io` 拉取大体积 bottle 超时缓慢 | 切换清华镜像 `HOMEBREW_BOTTLE_DOMAIN=https://mirrors.tuna.tsinghua.edu.cn/homebrew-bottles` 并分批安装；2m23s 完成 JDK 17 + Maven，1m31s 完成 MySQL 8.0 + JMeter 5.6.3 |
| 2 | JDK / Maven 对齐 | 安装 `maven` 时自动拉取了 `openjdk 27`，与课程要求的 JDK 17 不一致 | `openjdk@17` 在 Homebrew 中属于 keg-only，未自动写入默认 PATH | 显式设置 `JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home` 并将 `/opt/homebrew/opt/openjdk@17/bin` 置于 `PATH` 最前；`mvn -v` 验证输出 `Java version: 17.0.21.1` |
| 3 | 依赖与构建 | `mvn -o -DskipTests package` 报错 `Cannot access central in offline mode` | 首次下载依赖使用的是 `settings.xml` 中的 `aliyunmaven` 镜像 ID，离线模式未指定 `-s settings.xml` 导致 Maven 查找默认 `central` 缓存标识失败 | 统一使用 `mvn -B -s settings.xml ...` 指定阿里云镜像配置，`BUILD SUCCESS` |
| 4 | 前端单测 | Node.js v26.13.0 运行 `vitest run` 报错 `TypeError: Cannot read properties of undefined (reading 'clear')` 并提示 `--localstorage-file` 警告 | Node v26 新增了原生实验性 `localStorage` 占位对象，覆盖了 jsdom 的默认 `localStorage` 实现 | 在 `frontend/src/__tests__/platform.spec.ts` 的 `beforeEach` 中通过 `vi.stubGlobal('localStorage', ...)` 注入内存存储实现；6/6 用例 100% 通过，行覆盖率 80.87% |
| 5 | 后端单测 | `PrescriptionAndAiServicesTest` 断言违规条数失败：`expected: <5> but was: <4>` | 逐条核对测试用例：D001 触发超日剂量 + 青霉素过敏（2条）、D002+D003 触发重复活性成分（1条）、D901 触发禁流转（1条），实际应为 4 条而非 5 条 | 人工核验临床规则引擎输出无漏检后，修正测试断言为 4 条；重跑 `mvn test jacoco:report`，11/11 通过，行覆盖率 84.41% |
| 6 | AI 联调与入库 | 运行期调用 AI 导诊/健康咨询报错 `SQL Error: 1406, Data too long for column 'ai_response'`，且自定义 API 中转地址未生效 | ① Hibernate 6 将未指定 `columnDefinition` 的 `@Lob String` 映射为 MySQL `TINYTEXT`（仅 255 字节），长文本回复入库截断；② 中转配置 URL 已包含 `/chat/completions`，且后端未自动加载本地 `.env` | ① 将 `ai_response`/`masked_prompt`/`findings_json`/`ai_comment` 统一改为 `LONGTEXT` 并对现网 `yyj_med` 执行 `ALTER TABLE`；② `DeepSeekClient` 兼容完整端点 URL 并延长超时至 30s；③ 通过 `spring.config.import` 自动读取已写入 `.gitignore` 的 `.env`，实现零硬编码密钥直连真实模型 |
