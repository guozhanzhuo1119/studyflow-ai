# 归档 Agent 核心链路（D2 现状梳理）

> 本文记录首页「对话归档」Agent 从接收请求到写库的完整链路，作为 D4 补测试的靶子，也是面试讲解的核心素材。
> 全部基于当前代码（2026-12-16），不含设想。

## 一句话概括

用户在家页聊天框粘贴文本 → Java 读出真实知识结构喂给模型 → LangChain4j 驱动多轮 Agent（工具真执行、结果回喂）→ 产出结构化预览草稿（**不写库**）→ 用户确认后才写库（**可撤销**）。

核心设计：**AI 只出草稿（低自主）、Java 守数据主权（幻觉校验）、写库需用户确认（可回滚）**。

## 链路五步

```
前端聊天框 → ① ArchiveController → ② ArchiveService 组装上下文
           → ③ StudyAgent 多轮真 Agent（@Tool 查重/查知识点 → 结果回喂）
           → ④ toView 校验 → 预览草稿（不写库）
           → 用户点确认 → ⑤ agent-commit 写库 → problems 表（可 DELETE 撤销）
```

前三步和第四步都是**只读**，只有用户确认后的第五步才写数据库。

---

## ① 入口层：ArchiveController

文件：`controller/ArchiveController.java`

- 路由：`POST /api/archive/chat`，需要 JWT（`/api/**` 全放行认证）。
- 请求体：`ArchiveChatRequest { message, mode, history }`（`message` 标 `@NotBlank`）。
- 职责极薄：只做 `@Valid` 校验后转调 `archiveService.chat(request)`，不碰业务逻辑。
- 响应：`ArchiveChatResponse { reply, actions }`。

## ② 编排层：ArchiveService.chat

文件：`service/ArchiveService.java`

**这一段是整个链路的"护栏中枢"**，做三件事：

1. **取真实结构**：从 `disciplineMapper / subjectMapper / knowledgePointMapper` 查出库中真实的学科、科目、知识点，拼成 `id | 类型 | 名称 | 路径` 文本塞进 prompt。AI 不知道你库里有什么，不喂给它就会编 id。
   - 知识点最多展示 `MAX_STRUCTURE=80` 条，避免 prompt 过长；但**所有真实 id 都进 `knownIds` 集合**，供第④步校验（即使没塞进 prompt）。
2. **组装 system instruction**（`buildInstruction`）：内联护栏 prompt，包含——
   - 数据主权铁律：绝不写库、题干/选项/答案必须逐字来自用户、目标 id 必须真实；
   - 工具说明：`findSimilarQuestions` 查重、`lookupKnowledgePoint` 查真实知识点 id；查不到也要出草稿（id 留空），不要停在工具这步；
   - 输出契约：只输出 `{"reply":..., "actions":[...]}` 的 JSON，四种 `type`（`create_problem` / `archive_note` / `create_discipline` / `reply`）；
   - 严格/宽松模式、最近 `MAX_HISTORY=12` 条对话。
3. **调 Agent 并映射**：`studyAgent.chat(instruction, message)` 返回 `StudyReply`，异常包成 502；每个 `StudyAction` 经 `toView` 转成前端预览。

## ③ 真 Agent 层：StudyAgent + StudyTools + AgentConfig

文件：`ai/StudyAgent.java`、`ai/StudyTools.java`、`config/AgentConfig.java`

**这是"真 Agent"与"单轮结构化输出"的分界线。**

- `StudyAgent` 是 LangChain4j `AiServices` 接口，用 `@SystemMessage("{{instruction}}")` + `@UserMessage("用户本轮输入：{{message}}")` 绑定参数，返回 `StudyReply`。
- `AgentConfig.studyAgent` 用 `AiServices.builder()` 装配：
  - `.chatModel(studyChatModel)` —— `OpenAiChatModel` 指向 DeepSeek（`baseUrl/model/temperature/timeout` 来自 `AiProperties`）；
  - `.tools(studyTools)` —— 注册两个只读工具；
  - `.maxToolCallingRoundTrips(6)` —— 限制最多 6 轮，防止死循环烧 token。
- 框架自动跑循环：**模型决策 → 调用 `@Tool`（真执行）→ 结果作为 `ToolExecutionResultMessage` 回喂 → 模型再决策 → … → 不再调工具时输出 `StudyReply`**。
- 两个只读工具（都不写库）：
  - `findSimilarQuestions(content)`：调 `ProblemService.search` 查重，**只返回题目 id + 标题摘要 + 相似度**，不含题干/答案正文——从工具层杜绝 AI 抄题库当新题；
  - `lookupKnowledgePoint(keyword)`：按名称 `LIKE` 查真实知识点（限 8 条），查不到明确返回"未找到，禁止编造 id"——从源头治理幻觉 id。

## ④ 防线层：toView 校验（只读）

文件：`service/ArchiveService.java` 的 `toView` / `sourceCheck`

AI 返回的东西**不直接信**，逐条动作校验后降级：

- **幻觉 id 清空**：`create_problem` 的 `knowledge_point_id` 不在 `knownIds` 里 → 清空（第 226 行）。
- **来源校验**：题干前 12 字或 `source_excerpt` 是否出现在用户原文（`compact` 去空白后包含）→ `sourceOk = ok|warn`（第 234、286 行）。这不是断言，只是提示用户"这句可能不是你原文"。
- **类型归一化**：`question_type` 归一到 `single|multiple|judge|blank|short`；`difficulty` 钳到 1–5。
- **归档归属修正**：AI 常把查到的知识点 id 标成 `discipline`，按真实 id 归属重判为 `knowledge_point`/`subject`/`chapter`/`section`；id 不存在则 `needCreate=true`（兜底"新学科"）。
- 产物 `ArchiveActionView` 只是**预览草稿**，一个字都没写库。

## ⑤ 写库层：确认后 commit（可撤销）

文件：`controller/ProblemController.java` 的 `POST /api/problems/agent-commit`、`service/ProblemService.java` 的 `createFromAgent`

- 用户点"确认录入"，前端才发 `agent-commit`，`ProblemService.createFromAgent` 真正 `problemMapper.insert`。
- 兜底：知识点 id 为空 → 归到库里第一个真实知识点（找不到则报错提示先建知识结构）；id 不存在 → 400 拒绝。
- `options` 校验为合法 JSON 数组字符串，否则存 `[]`，避免脏数据。
- 撤销：`DELETE /api/problems/{id}`，走既有 CRUD。

## 数据契约（snake_case 前后端约定）

| 结构 | 字段 |
|---|---|
| `ArchiveChatRequest` | `message`、`mode`(strict/loose)、`history[{role,content}]` |
| `ArchiveChatResponse` | `reply`、`actions[]` |
| `ArchiveActionView` | `type`、`trigger`、`confidence`、`ownerType`、`ownerId`、`targetName`、`pathLabel`、`title`、`content`、`needCreate`、`createOnly`；录题额外 `questionType`、`options`、`answer`、`explanation`、`difficulty`、`sourceOk` |
| `StudyReply`（AI 返回） | `reply`、`actions[]`（`safeActions()` 空安全） |
| `StudyAction` | 统一草稿：`type` + 归档字段 + 录题字段（缺失忽略） |

## 面试讲解要点（这个项目最值钱的地方）

1. **真 Agent 的证据**：不是正则、不是单轮问答——`@Tool` 真执行、结果真回喂、最多 6 轮由模型自主决定下一步。
2. **低自主设计**：AI 只出预览草稿，绝不裸写库；数据主权留在 Java。可讲"为什么这样设计"——防幻觉、防污染题库、用户可先看再决定。
3. **来源护栏**：题干必须逐字来自用户（`sourceCheck`），查重工具只返摘要不返正文——从工具层和校验层两处堵住 AI 编题。
4. **可回滚**：写库独立成 `agent-commit`，撤销走 `DELETE`；出问题能撤回。
5. **防死循环**：`maxToolCallingRoundTrips(6)` 限制轮数，控制 token 成本。

## D4 测试靶点（下一步）

这条链路作为 D4 补测试的靶子。真正跑它要调 DeepSeek（花钱）+ 造 JWT，因此测试时用 **mock 替换 `StudyAgent`**，测"编排逻辑"而非真调模型。建议覆盖：

- 金路径：合法输入 → 返回 `reply` + 一条 `create_problem` 草稿；
- 非法输入：空 `message` → 400；
- 幻觉防护：AI 返回不存在的 `knowledge_point_id` → `toView` 清空，不写库；
- 模式差异：strict 下不确定时出 `reply` 追问，loose 下出 inferred 草稿；
- 工具降级：查重工具抛异常 → 不中断，仍能出草稿。
