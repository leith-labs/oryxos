<div align="center">

<img src="docs/images/logo.svg" alt="OryxOS" width="360">

**Java 原生、面向企业私有部署的 Agent OS**

一个企业能完全掌控的 Agent 统一底座：私有部署、可审计、与 Java 技术栈对齐、数据不出企业。

![Java](https://img.shields.io/badge/JDK-21+-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen)
![Spring AI Alibaba](https://img.shields.io/badge/Spring%20AI-Alibaba-blue)
![Status](https://img.shields.io/badge/status-design%20%2F%20WIP-yellow)

[简介](#简介) · [核心能力](#核心能力) · [快速开始](#快速开始) · [架构](#架构) · [路线图](#路线图) · [文档](#文档) · [参与贡献](#参与贡献)

</div>

---

> [!NOTE]
> OryxOS 目前处于**设计 / 早期开发阶段**，下文中的命令与接口来自设计文档，尚未全部实现。

## 简介

OryxOS 装在企业自己的 K8s、虚拟机或物理机上，作为统一底座，在其上运行各种业务 Agent（运维助手、客服助手、HR 助手、销售助手、知识管理助手……）。所有 Agent 共享同一套 **模型路由、工具调用、记忆系统、沙箱执行、渠道接入与对外 API**。

**Agent 是配置出来的，不是写出来的**：一个目录、一份 `AGENT.md`，就是一个可运行的业务 Agent。

### 为什么是 OryxOS

- **Java 生态的缺位**：业界开源 Agent OS（OpenClaw 基于 Node.js、Hermes Agent 基于 Python）已验证了这套设计，但 Java 生态里还没有定位于"Agent OS"的项目。Spring AI 解决了 LLM 调用层，缺的正是上面那一层。
- **为严监管企业设计**：数据不出企业、全链路可审计、纳入现有 IT 与安全治理流程，安全是 day one 的设计而非事后补丁。
- **装一个 Agent 底座，像装一个 Spring Boot 应用一样自然**：复用企业现有的 Java 运维工具链（Prometheus、SkyWalking、Arthas、Nacos……）。

### 设计目标

| 统一 | 私有 | 易接入 | 可观测 |
|:---:|:---:|:---:|:---:|
| 多个 Agent 共享一套底座 | 数据与部署完全在企业手里 | 标准 Spring Boot 工程，直连现有系统 | 结构化日志、指标、健康检查 |

## 核心能力

| # | 能力 | 说明 |
|---|------|------|
| 1 | **对接 LLM** | Provider 抽象层接入 DeepSeek、通义、Kimi、智谱、混元、豆包、Anthropic、OpenAI，以及 Ollama / vLLM 等本地推理服务，无 lock-in |
| 2 | **ReAct 循环** | 自实现的 Reason + Act 引擎，Agent 自主决定调用哪个工具、何时结束 |
| 3 | **Memory 记忆** | 会话记忆（SQLite 持久化、跨重启恢复）+ 长期记忆（`MEMORY.md`，跨对话记住偏好与决策） |
| 4 | **Tool 体系** | 内置文件 / Shell / HTTP / 记忆 / 通知工具；业务方三档扩展：零代码 `AGENT.md` + MCP、轻代码自写 MCP server、重代码 `@Tool` Java Bean |
| 5 | **Web Service** | 完整 REST API，业务系统用 HTTP 即可接入 Agent |

此外还有：**定时任务**（cron 到点自动运行 Agent）、**白名单沙箱**（路径 / 命令 / 域名）、**审计落库**（每次 LLM 与 Tool 调用均有记录）、**多 Agent 并存**。

## 快速开始

### 环境要求

- JDK 21+
- Maven 3.9+
- 至少一个 LLM Provider 的 API Key（如 DeepSeek 或 Kimi）

### 构建与运行

```bash
# 构建 fat JAR
mvn clean package

# 初始化工作区（在当前目录创建 .oryxos/）
java -jar oryxos.jar init

# 创建一个 Agent
java -jar oryxos.jar profile create weather

# 交互对话
export DEEPSEEK_API_KEY=sk-xxx
java -jar oryxos.jar chat --profile weather

# 启动 HTTP API 服务（默认端口 8080）
java -jar oryxos.jar serve
```

### 定义一个 Agent

一个目录就是一个 Agent：`.oryxos/agents/<name>/AGENT.md`，frontmatter 是运行配置，正文是任务指令。

```markdown
---
name: daily-weather
description: 每天早上查询天气并推送穿搭建议
provider:
  name: deepseek
  model: deepseek-chat
tools:
  - http_get
  - notify
schedules:
  - cron: "0 0 8 * * *"
    zone: Asia/Shanghai
    message: 查询今天北京的天气并给出穿搭建议
settings:
  max_iterations: 10
---

你是一个天气助手。查询天气后，给出简洁的穿搭建议，
并通过 notify 推送到 team-lark 渠道。
```

需要更多能力时，在 Agent 目录下通过 `skills/` 软连接绑定公共 Skill、放 `scripts/` 脚本，或在 `.oryxos/mcp_servers.yaml` 中接入现成的 MCP server，**全程无需写 Java 代码**。

### 通过 REST API 调用

```bash
# 无状态调用一次 Agent
curl -X POST http://localhost:8080/api/v1/agents/daily-weather/invoke \
  -H 'Content-Type: application/json' \
  -d '{"message": "北京今天穿什么？"}'
```

<details>
<summary>核心阶段 10 个端点</summary>

| 类别 | 端点 | 说明 |
|------|------|------|
| 会话管理 | `POST /api/v1/sessions` | 创建会话 |
| 会话管理 | `POST /api/v1/sessions/{id}/messages` | 发消息 |
| 会话管理 | `GET /api/v1/sessions/{id}` | 查历史 |
| 会话管理 | `DELETE /api/v1/sessions/{id}` | 归档会话 |
| Agent 调用 | `POST /api/v1/agents/{name}/invoke` | 无状态调用 |
| Profile | `GET /api/v1/profiles` | 列出 Agent |
| Memory | `GET /api/v1/memory` | 查长期记忆 |
| Tool | `GET /api/v1/tools` | 列出可用工具 |
| 系统 | `GET /api/v1/health` | 健康检查 |
| 系统 | `GET /api/v1/info` | 运行信息 |

</details>

<details>
<summary>命令行</summary>

| 命令 | 说明 |
|------|------|
| `oryxos init` | 初始化工作区 |
| `oryxos status` | 查看配置和运行状态 |
| `oryxos chat [--profile <name>]` | 交互对话 |
| `oryxos serve` | 启动 HTTP API 服务 |
| `oryxos gateway` | 启动多渠道守护进程 |
| `oryxos profile list / create / show / delete` | Agent 管理 |
| `oryxos provider list` | 列出已配置的 Provider |
| `oryxos tool list` | 列出已注册的 Tool |
| `oryxos session list` | 列出会话历史 |

</details>

## 架构

<p align="center">
  <img src="docs/images/architecture.svg" alt="OryxOS 整体架构：接入层 → 引擎层 → 能力层 → 基础层" width="900">
</p>

- 三种触发源（人推的 CLI / Web，钟推的 Scheduler）汇入同一个 `AgentService`，ReAct 引擎不感知消息来源。
- ReAct 循环由 OryxOS 自己实现；Spring AI 只承担 Provider 抽象、协议转换与 Tool Schema 生成。
- 内置 Tool、`@Tool` Bean 与 MCP Tool 统一抽象为 `OryxTool`，执行前经 `Sandbox` 校验，结果写入审计表。

### 技术栈

JDK 21 · Spring Boot 3.x · Spring AI / Spring AI Alibaba · Spring MVC + 虚拟线程 · SQLite + Spring Data JPA · Picocli · MCP Java SDK · Logback

### 工作区结构

```text
.oryxos/
├── agents/            # 每个子目录 = 一个 Agent（AGENT.md + skills/ + scripts/）
├── skills/            # 公共 Skill 库
├── memory/MEMORY.md   # 长期记忆
├── sessions/          # 会话数据
├── logs/              # 结构化日志
├── mcp_servers.yaml   # MCP server 配置
├── AGENTS.md          # Bootstrap：项目级行为说明
├── SOUL.md            # Bootstrap：Agent 人格
├── USER.md            # Bootstrap：用户偏好
└── oryxos.db          # SQLite
```

## OryxOS 与相关项目

| | OryxOS | 编排平台（Dify / Coze） | 框架（Spring AI / LangChain） |
|---|---|---|---|
| 产物 | 常驻运行的 Agent | workflow 流程 | 代码库 / SDK |
| 运行环境 | 自带，装好即用 | 平台运行时 | 需自行搭建 |
| 关系 | — | 互补：可作为 OryxOS 的上层客户端 | 复用：OryxOS 的 LLM 层基于它实现 |

OryxOS 与 OpenClaw、Hermes Agent 同属 Agent OS，采用相同的 markdown + frontmatter 目录形态；前两者偏个人与小团队，OryxOS 定位企业场景。

## 路线图

- [ ] **核心阶段：运行时内核**
  - [ ] US-1 对接 LLM（Provider 抽象）
  - [ ] US-2 ReAct 循环 + CLI Channel
  - [ ] US-3 Memory（会话 + 长期记忆）
  - [ ] US-4 Tool 体系（内置 Tool、MCP Client、Sandbox）
  - [ ] US-5 Web Service + SQLite 持久化 + 审计落库
  - [ ] 定时任务、多 Agent 并存、项目主页
- [ ] **扩展阶段：企业级治理**
  - 企业微信 / 飞书 / 钉钉 / Slack 渠道
  - Provider Fallback 与自适应路由
  - Memory 语义检索、情景记忆
  - Tool Policy、容器级 Sandbox
  - SSO、多租户、RBAC、完整审计、Web 管理台
  - 集群化部署与高可用
- [ ] **社区共建**：Skills Marketplace、多语言 SDK、K8s Operator、GraalVM Native Image……

## 文档

| 文档 | 内容 |
|------|------|
| [业界调研](docs/IndustryResearch.md) | Agent OS 格局、Java 生态缺位、OryxOS 定位 |
| [需求文档](docs/DemandAnalysis.md) | 功能与非功能需求、验收标准 |
| [技术方案](docs/TechnicalSolution.md) | 架构设计、模块职责、关键技术决策 |
| [AI 编程指南](docs/AiProgrammingGuide.md) | 基于 Spec-Kit 的实施方法与 user story 拆分 |

## 参与贡献

欢迎任何形式的贡献：提 Issue、改进文档、提交代码。

1. Fork 本仓库并创建分支：`git checkout -b feature/your-feature`
2. 阅读 [CLAUDE.md](CLAUDE.md) 中的项目原则（如禁用 Spring AI 自动 tool 执行、审计落库等）
3. 提交改动并附上测试
4. 发起 Pull Request

## 许可证

许可证待定。
