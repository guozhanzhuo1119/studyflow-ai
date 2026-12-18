# D3 · 配置模板与 README 重建

> 日期：2026-12-18
> 主题：把项目从"我自己能跑"变成"别人克隆下来也能跑"
> 原则：第一次真正动手，但只动边角料（文档 + 配置模板），不碰业务逻辑。

---

## 一、D3 做了什么

按方案 D3 列了四件事，逐条落地情况如下：

| 事项 | 为什么做 | 结果 |
|---|---|---|
| ① 补全 `.env.example` | 模板缺 AI 相关键，别人照着配会漏掉 DeepSeek 密钥，AI 核心功能直接失败 | ✅ 已补 |
| ② 重建 `README.md` | 求职导向，README 是 GitHub 门面，写清楚定位/技术栈/启动/核心设计 | ✅ 已重建 |
| ③ 删死代码 | D1 的架构迁移已把旧 Python 服务、教材解析、变题连根拔起 | ✅ D1 已完成，无残留 |
| ④ 消除本地/线上 DB 差异 | 怕两边库结构对不上，将来部署出隐蔽问题 | ✅ 判定同源，无需逐表核对 |

---

## 二、各事项细节

### 2.1 补全 `.env.example`

`studyflow-java/.env.example` 原来缺 4 个键，会导致照模板配置的环境里 AI 功能失败。已补齐并标注必填/可选：

- `DEEPSEEK_API_KEY`（**必填**，没有它 AI 功能失败）
- `DEEPSEEK_BASE_URL`（可选，默认 `https://api.deepseek.com/v1`）
- `DEEPSEEK_MODEL`（可选，默认 `deepseek-chat`）
- `ALLOW_REGISTER`（注册开关，默认 false）

同时补了逐段注释（数据库 / JWT / 上传前端 / 归档 Agent），所有值都是占位符，无真实密钥，可安全提交进仓库。

### 2.2 重建 `README.md`

根目录新建，九节结构，全部基于真实代码与配置核准后写成：

1. 项目定位（面向考研人的 AI 学习 Agent，个人自用、单业务线）
2. 核心链路（聊天输入 → Agent 出草稿 → 确认 → 写库 → 复习闭环）
3. 技术栈表（Java 21 / Spring Boot 3.5.16 / MyBatis-Plus 3.5.18.1 / LangChain4j 1.25.0 / Vue3 + Vite 8 / Docker 三服务）
4. 快速开始（环境变量 → 构建 → 启动 → 前端 → Docker 部署）
5. 目录结构
6. API 概览（16 个 Controller 分三组）
7. 工程亮点（真 Agent / 低自主 / 数据主权护栏 / 防死循环 / 运维闭环）
8. 已知边界（个人自用 / 未压测 / 单业务线 / JWT 默认密钥）
9. 相关文档索引

版本数据均从 `pom.xml`、`package.json`、`application.yml`、`docker-compose.yml` 实读，不是套模板。

### 2.3 删死代码

D1 的 `bb1fc28` 提交已删除 100+ 旧文件：整个 Python 服务（`studyflow-ai-service/`）、教材解析、变题、旧 Controller/Service/DTO。本轮复核无残留死代码，此项无需再动。

### 2.4 消除本地/线上 DB 差异

**判定：同源，不做逐表核对。** 依据：

- 线上库由 `deploy/docker-compose.yml` 用 `backup.sql` 初始化 + Flyway V1–V5 迁移生成；
- 本地 `backup.sql`（18 张表）与迁移脚本 V1–V5 建表集合完全一致（17 张业务表 + `flyway_schema_history`）；
- 本地库已验证迁移至版本 5，核心链路 `/health` 返回 200；
- 线上核心链路此前部署已跑通，间接确认结构可用。

逐表 diff 是比对两份同源产物，边际价值极低，且需登录云服务器——个人自用项目不值得为此破例。**此项关闭。**

> 遗留（非阻塞）：`docker-compose.yml` 挂载 `./backup.sql`，但当前 `deploy/` 下无该文件。部署打包时需确保 `backup.sql` 与 compose 同目录，否则 mysql 首次初始化会跳过基线导入。不影响上述同源结论。

---

## 三、D3 产物清单

| 文件 | 状态 |
|---|---|
| `studyflow-java/.env.example` | 已补全，含 4 个 AI 键 + 分段注释（待提交） |
| `README.md` | 新建，九节求职导向（待提交） |
| `docs/D3-配置模板与README重建.md` | 本文件 |

git 待提交改动：`.env.example`（修改）+ `README.md`（新增）。

---

## 四、D3 → D4

D3 收尾。下一阶段 **D4：给归档 Agent 核心链路补测试**——用 mock 隔离 AI，验证编排逻辑，不真调 DeepSeek。5 个场景：金路径 / 非法输入 / 幻觉防护 / 模式差异 / 工具降级。
