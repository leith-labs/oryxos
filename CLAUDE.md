# CLAUDE.md

本文件给在 OryxOS 仓库中工作的 Claude Code 提供项目上下文与必须遵守的规则。

## 项目简介

OryxOS 是基于 **Java** 实现、面向企业私有部署的 **Agent OS**：装在企业自己的 K8s / 服务器上作为统一底座，在其上运行多个业务 Agent，共享 LLM 接入、ReAct 引擎、工具调用、记忆、沙箱、对外 REST API。

- 核心阶段交付 **运行时内核**（五大核心能力）；多租户、SSO、完整审计、Tool Policy 等治理层属于 **扩展阶段**，不要提前实现。
- 定位是 **运行时，不做编排**：不做可视化 workflow、复杂任务分解、多 Agent 显式协作。

当前仓库状态：已完成 Maven 多模块骨架（核心阶段 9 个模块，groupId/包名 `io.oryxos`），各模块尚无业务代码。构建：`mvn clean package`（需 JDK 21+），产物 `oryxos-boot/target/oryxos.jar`。

关键版本：Spring Boot 3.5.16 · Spring AI 1.1.8 · Spring AI Alibaba 1.1.2.3 · MCP Java SDK 0.18.3（与 Spring AI 对齐）。Spring AI 2.x 需要 Spring Boot 4，不要升级。Provider 模块只引入模型模块（`spring-ai-openai`、`spring-ai-alibaba-dashscope`），**不引入 starter**，避免自动配置出多个 `ChatModel` Bean。

## 文档（单一事实来源）

| 文档 | 回答什么 |
|------|---------|
| [docs/IndustryResearch.md](docs/IndustryResearch.md) | Why：业界格局、Java 生态缺位、OryxOS 定位与边界 |
| [docs/DemandAnalysis.md](docs/DemandAnalysis.md) | What：功能/非功能需求、命令、端点、数据模型、验收标准 |
| [docs/TechnicalSolution.md](docs/TechnicalSolution.md) | How：架构、模块职责、关键技术决策 |
| [docs/AiProgrammingGuide.md](docs/AiProgrammingGuide.md) | 实施方法：Spec-Kit、5 个 user story 及依赖顺序 |

**冲突时的优先级**：技术方案（最新）> 需求文档 > 编程指南 > 业界调研。实现前若发现文档间矛盾（见下文"已知不一致"），先向用户确认，不要自行选择。

## 技术栈

JDK 21 · Spring Boot 3.x · Spring AI + Spring AI Alibaba · Spring MVC + 虚拟线程 · 自实现 ReAct loop · SQLite + Spring Data JPA · SnakeYAML · Picocli · MCP Java SDK · Logback/SLF4J。Maven 多模块，打成单个 fat JAR（`java -jar` 运行）。

## 不可违反的原则（Constitution）

1. **JDK 21 + Spring Boot 3.x 单体应用**，Maven 多模块，单二进制部署。
2. **自实现 ReAct loop**（`ReActLoop`），不使用 Spring AI 的 Agent 抽象。
3. **Spring AI 只用一半**：只用 Provider 抽象、协议转换、`@Tool` 的 JSON Schema 生成。**必须禁用 Spring AI 的自动 tool 执行**，工具调度只由 `ReActLoop` + `ToolExecutor` 负责（否则 tool 会被调两次）。
4. **Provider 显式映射**：`ProviderService` 维护 provider name → `ChatModel` 的显式映射，**禁止**靠扫描容器中所有 `ChatModel` Bean 的类型扫描。
5. **Tool 统一抽象**：内置 Tool、`@Tool` Bean、MCP Tool 都包装为 `OryxTool`（`getName`/`getDescription`/`getInputSchema`/`execute` → `ToolResult`），注册到 `ToolRegistry`；Tool 相关代码合并在一个 `oryxos-tool` 模块，不拆分。
6. **Agent 目录不是 Tool**：`.oryxos/agents/<name>/AGENT.md`（frontmatter = 运行配置，正文 = 任务指令）由 core 的 `AgentLoader.deriveProfile()` / `ContextLoader` 处理，作为 prompt 输入源。Skill 也不是 Tool，不进 `ToolRegistry`。
7. **审计 day one 落库**：每次 Tool 调用写 `tool_invocations`、每次 LLM 调用写 `llm_calls`，不能只写日志。
8. **Sandbox 接口先行**：调用方只依赖 `Sandbox.enforce(SandboxAction)`；核心阶段唯一实现 `WhitelistSandbox`（路径/命令/域名白名单，处理 `../` 穿越）。**不使用 Java `SecurityManager`**（JDK 21 不可用）。
9. **统一入口**：CLI、Web Service、`AgentScheduler`（cron）三种触发源都调用 `AgentService.process`，`ReActLoop` 不感知来源。
10. **密钥不落明文**：配置中用 `${ENV_VAR}` 占位，由 `ConfigLoader` 从环境变量解析并校验。
11. **同步执行模型**：同步阻塞 + 虚拟线程，不引入响应式编程。
12. 每个 user story 完成后要有可演示 Demo；优先跑通，再求完美。

## 核心架构速览

- **接入层**：`CliChannel`（`oryxos chat`）、Web Service（`oryxos serve`，`/api/v1/...` 10 个核心端点）、`AgentScheduler`
- **引擎层**：`AgentService` → `ReActLoop`（默认最多 10 轮）→ `PromptBuilder`（system prompt + Bootstrap + Memory + 历史 + Tool 列表）/ `ToolExecutor`
- **能力层**：`ProviderService`、`MemoryService`（门面：会话记忆 `SessionManager` + 长期记忆 `MEMORY.md`，工具 `save_memory`/`recall_memory`）、`ToolRegistry`（内置 Tool + MCP Client）、`NotifyTools`
- **基础层**：`AgentLoader`/`ProfileRegistry`、`ContextLoader`（Bootstrap：`AGENTS.md`/`SOUL.md`/`USER.md`）、SQLite、`ConfigLoader`

工作区目录 `.oryxos/`：`agents/`、`skills/`、`memory/MEMORY.md`、`sessions/`、`logs/`、`mcp_servers.yaml`、Bootstrap 文件、`oryxos.db`。

## 实施顺序（user story）

```text
US-1 对接 LLM → US-2 ReAct 循环 → ┌ US-3 Memory ┐ → US-5 Web Service
                                  └ US-4 Tool   ┘
```

## 常见错误清单（写代码前自查）

- 启用了 Spring AI 自动 tool 执行 → 必须禁用
- Provider 用类型扫描 → 改为显式 name 映射
- 把 Tool 拆成多个模块 → 合并为 `oryxos-tool`
- 把 `AGENT.md` / Skill 当成 Tool → 归 core 的上下文加载
- 审计表只写日志没落库 → 写 `tool_invocations` / `llm_calls`
- 把 Memory 和 Session 合并 → 保持 `MemoryService` 门面
- 依赖 `hibernate.ddl-auto=update` 做 SQLite 表结构演进 → 使用迁移脚本

## 已知文档不一致（需用户确认后再实现）

1. 模块数：编程指南/技术方案第 13 章为 9 个，技术方案第 10 章列出 14 个（含 persona、knowledge、飞书/企微/钉钉渠道等后续迭代内容）。
2. 验收 Demo：编程指南 5 个、需求文档 2 个、技术方案 3 个（每日天气、每日科技日报、每日 GitHub 日报）。
3. 内置 Tool 数量：需求文档写 5 个（表格列 8 个），技术方案为 9 个（含 `notify`）。
4. Skill 加载：需求文档写正文注入 prompt；技术方案为只注入元数据、正文经 `read_file` 按需读取（以技术方案为准倾向）。
5. Memory：需求文档为极简 `MEMORY.md` + 关键词检索；技术方案扩展为 Markdown/SQLite/Mem0 三后端 + 核心/归档分区 + 向量检索。
6. 表结构管理：技术方案内同时出现"Flyway"与"手工建表脚本"。
7. CLI 命令：12 个 vs 13 个（`agent import`）。

## 协作约定

- 文档与注释使用中文；代码标识符使用英文。
- 不要修改 `docs/` 中的需求/技术决策，除非用户明确要求。
- 增量改动小步提交，每个 user story 完成后单独 commit，便于回退。
