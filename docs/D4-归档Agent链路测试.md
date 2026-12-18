# D4 · 归档 Agent 链路测试

> 日期：2026-12-18
> 主题：给归档 Agent 核心链路补自动化测试，把项目最亮的架构点变成可验证、可讲清楚的面试素材
> 原则：用 mock 隔离外部依赖（不真调 DeepSeek、不连 MySQL），只验证编排逻辑；一次只落地一个场景，跑通再扩。

---

## 一、D4 做了什么

按方案 D4 计划了 5 个测试场景，本轮先落地第 1 个（金路径），跑通并固化：

| 场景 | 状态 | 说明 |
|---|---|---|
| ① 金路径（合法建题草稿） | ✅ 已完成并通过 | 本轮产出 |
| ② 非法输入 | ⬜ 待办 | 下一轮 |
| ③ 幻觉防护（AI 编造 id） | ⬜ 待办 | 下一轮 |
| ④ 模式差异（strict / 宽松） | ⬜ 待办 | 下一轮 |
| ⑤ 工具降级 | ⬜ 待办 | 下一轮 |

先把最关键的一条链路用测试锁死，再逐步扩边界——避免一口气堆 5 个测试却都在红着调。

---

## 二、金路径测试细节

### 2.1 测的是哪条链路

> 用户对话输入 → Agent 产出草稿 → 校验/映射 → 返回预览（不写库）

这是整个项目最核心、也最能体现设计的一条链路：**AI 只出草稿，人确认后才写库**。测试把它固化成代码证据。

### 2.2 怎么隔离外部依赖

用 Mockito 造了 4 个 mock 对象，顶掉所有外部依赖：

- `StudyAgent`（AI）——不真调 DeepSeek
- `DisciplineMapper` / `SubjectMapper` / `KnowledgePointMapper`（数据库）——不连 MySQL

并手工造了一份"库里真实存在的结构"（学科 / 科目 / 知识点），让知识点 id 是真实值，而不是 AI 瞎编的。

### 2.3 断言了什么

`ArchiveServiceTest.goldPath_createProblemWithRealKnowledgePoint_staysAsPreview`：

- Agent 回复原样透传给用户
- 产出且仅产出 1 条 `create_problem` 草稿
- 草稿字段正确：标题、题干、题型（judge）、答案、难度（3）
- 真实知识点 id 被保留，名称取库里的真实名称（幻觉防护生效）
- 题干来自用户原文 ⇒ 来源校验 `sourceOk = ok`
- **`needCreate = false`：只是草稿，没有真正写库**（低自主 Agent 的安全护栏）
- 验证 Agent 恰好被调用一次

### 2.4 运行结果

```
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
```

金路径通过。

### 2.5 一个无害的警告

运行时 Mockito 会打印 JDK agent 自附加的警告（`self-attaching ... will no longer work in future releases`）。原因：Mockito 5 的 inline mock maker 需要动态加载 agent，而未来 JDK 会默认禁止。**当前版本完全不影响测试**，属于"未来某天可能要处理"的提示，非阻塞。真要消除，后续给 surefire 配 `-XX:+EnableDynamicAgentLoading` 即可。

---

## 三、D4 产物清单

| 文件 | 状态 |
|---|---|
| `studyflow-java/src/test/java/com/studyflow/service/ArchiveServiceTest.java` | 新增，金路径测试，已通过 |
| `docs/D4-归档Agent链路测试.md` | 本文件 |

相关提交：`cb5d212` feat: 完成 D4 金路径测试并固化求职化文档与配置（已含测试文件 + README + .env.example + D3 总结）。

---

## 四、面试怎么讲这个测试

别只说"我会写单元测试"，要讲出三个层次：

1. **测什么、为什么重要**：测的是归档 Agent 的核心编排链路，是项目最亮的低自主 Agent 设计。
2. **怎么隔离**：用 mock 顶掉 AI 和数据库，不联网、不花钱、可重复，这是单元测试的基本功。
3. **证明了什么**：用断言证明"AI 不会绕过人类确认直接写库"——这是架构安全护栏，不是嘴上说的。

---

## 五、D4 → 后续

金路径已锁死。剩余 4 个场景（非法输入 / 幻觉防护 / 模式差异 / 工具降级）作为下一轮待办。这些更能体现对边界与安全的考量，面试加分，但工作量大，按需展开。
