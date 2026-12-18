# 学流智学（StudyFlow AI）

> 面向考研人的 AI 学习 Agent：把用户喂进来的原始内容，结构化成一棵考研知识树（题库 + 笔记），并围绕它做复习闭环。
> 当前为**个人自用**版本，只做考研一条业务线。

---

## 一、这个项目解决什么问题

考研复习里大量输入是「乱」的：一段真题、一句感悟、一张资料截图。手工整理成结构化资产（题目 → 知识点 → 错题）既慢又易错。

学流智学把这件事交给一个**真 Agent**：在首页聊天框把内容喂进去，Agent 自动查重、匹配真实知识点、产出结构化草稿；用户确认后才写库，之后可复习、组卷、回顾错题。

**设计灵魂**：AI 只出草稿（低自主），Java 守数据主权（护栏校验），写库需要用户确认（可撤销）。

---

## 二、核心链路（唯一）

```
首页聊天输入
  → Agent 多轮循环（查重工具 + 知识点工具，真执行、结果回喂）
  → 结构化草稿预览（幻觉 id 清空 + 来源校验）
  → 用户点「确认录入」
  → Java 写库（problems / study_items）
  → 按知识点复习 / 组卷 / 错题回顾
```

这条链路穿过 `Controller → Service → AiServices Agent → 只读工具 → 结构化输出 → 校验 → 写库`，是项目的看家本领。详见 [`docs/D2-归档Agent链路.md`](docs/D2-归档Agent链路.md)。

---

## 三、技术栈

| 层 | 技术 | 版本 |
|---|---|---|
| 后端 | Java / Spring Boot | 21 / 3.5.16 |
| 持久层 | MyBatis-Plus + MySQL | 3.5.18.1 / 8.0 |
| 数据库迁移 | Flyway | 随 Spring Boot（V1–V5） |
| AI Agent | LangChain4j AiServices + `@Tool` | 1.25.0 |
| 模型 | DeepSeek（OpenAI 兼容协议，直连） | deepseek-chat |
| 认证 | JWT（jjwt） | 0.12.6 |
| 前端 | Vue 3 + Vite + Element Plus | 3.5 / 8.3 / 2.14 |
| 部署 | Docker Compose（mysql + java + nginx） | — |

项目从 Python + 教材解析 + 变题的旧架构迁移而来，现已连根拔起，后端统一为 Java 单服务内置 Agent（无独立 AI 服务、无 8001 端口）。

---

## 四、快速开始

### 4.1 环境变量

复制模板并填写（模板里全是占位符，无真实密钥）：

```bash
cp studyflow-java/.env.example studyflow-java/.env
```

编辑 `.env`，至少填 `DB_PASSWORD` 和 `DEEPSEEK_API_KEY`。完整键名见 [`studyflow-java/.env.example`](studyflow-java/.env.example)。

### 4.2 本地启动（三件事）

前置：本机 MySQL 8.0 已启动，库 `studyflow_ai` 已建。

**① 构建后端**（用项目自带 Maven wrapper，离线优先）：

```bash
cd studyflow-java
./mvnw -q -o -DskipTests clean package
```

离线缓存缺依赖时，去掉 `-o` 重跑一次。

**② 启动后端**（`source` 把 `.env` 喂进环境变量，Flyway 在启动时自动迁移）：

```bash
cd ..
set -a; source studyflow-java/.env; set +a
java -jar studyflow-java/target/studyflow-java-0.0.1-SNAPSHOT.jar
```

看到 `Started StudyFlowApplication` 即成功。验证：`curl http://localhost:8080/health` 返回 `{"status":"ok"}`。

**③ 启动前端**：

```bash
cd frontend
npm install
npm run dev
```

> 说明：数据库迁移由 Flyway 在后端启动时自动完成，无需手动执行 SQL。迁移脚本在 `studyflow-java/src/main/resources/db/migration/`（V1–V5）。

### 4.3 Docker 部署

```bash
cd deploy
docker compose up -d --build
```

三服务：`mysql:8.0`（3306）、`java`（8080，仅本机回环）、`nginx:alpine`（80）。前端 dist 通过只读卷挂载给 java 和 nginx。

---

## 五、目录结构

| 路径 | 作用 |
|---|---|
| `studyflow-java/` | 后端源码 + 迁移脚本 + `.env` 模板 |
| `studyflow-java/src/main/java/com/studyflow/` | 分层代码（controller / service / mapper / entity / dto / config / security / ai） |
| `studyflow-java/src/main/resources/db/migration/` | Flyway 迁移（V1–V5） |
| `frontend/` | Vue3 前端源码 |
| `deploy/` | Docker Compose / Dockerfile / nginx 配置 |
| `schema/` | 数据库建表脚本 |
| `docs/` | 项目文档（D1 总结 / D2 项目地图 / 归档 Agent 链路） |
| `VERSION.md` / `BACKLOG.md` / `CHANGELOG.md` | 版本目标 / 候选需求池 / 变更记录 |

---

## 六、API 概览

后端 16 个 Controller，按用途分三组：

- **考研核心**：`/api/disciplines`、`/api/subjects`、`/api/chapters`、`/api/sections`、`/api/knowledge-points`、`/api/problems`、`/api/attempts`、`/api/wrong-book`、`/api/errors`、`/api/progress`
- **归档 Agent**：`POST /api/archive/chat`（出草稿）、`POST /api/problems/agent-commit`（确认写库）
- **辅助**：`/api/auth`（注册/登录/me）、`/api/upload`、`/api/study-items`、`/health`、`/`（前端托管）

所有 `/api/**` 需要 JWT；字段统一 `snake_case`。

---

## 七、工程亮点（面试讲解要点）

1. **真 Agent 而非结构化壳**：LangChain4j `AiServices` 多轮循环，`@Tool` 真执行（题库查重、知识点检索），结果回喂模型自主决定下一步——这是与「单轮结构化输出」的分界线。
2. **低自主设计**：AI 只产出预览草稿，从不裸写数据库；用户确认后才落库，且可 `DELETE` 撤销。
3. **数据主权护栏**：把库里真实学科/科目/知识点喂给 AI 防编造 id；返回后幻觉 id 直接清空、题干来源做校验，异常标 `warn`。
4. **防死循环**：`maxToolCallingRoundTrips=6`，结构树和对话历史都有截断上限。
5. **运维闭环**：Flyway 版本化迁移、JWT 认证、Docker 三服务部署、`pre-cleanup` 回滚基线 + 数据库备份。

---

## 八、已知边界（写进简历也这么写）

- 无真实外部用户，个人自用
- 未做高并发验证
- 只做考研一条业务线
- JWT_SECRET 本地有默认值兜底，公网部署前必须换成 64 位以上随机串

---

## 九、相关文档

- [`docs/D1-回滚基线与干净起点.md`](docs/D1-回滚基线与干净起点.md) — 求职化第一周 Day1：回滚基线、数据备份、现场验证
- [`docs/D2项目地图.md`](docs/D2项目地图.md) — 现状地图（模块 / 路由 / 表 / 外部调用）
- [`docs/D2-归档Agent链路.md`](docs/D2-归档Agent链路.md) — 核心链路逐段讲解 + 面试讲解要点
