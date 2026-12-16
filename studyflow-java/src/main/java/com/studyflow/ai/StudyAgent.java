package com.studyflow.ai;

import com.studyflow.ai.AiDtos.StudyReply;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 学习 Agent（AiServices 高级 API）。
 *
 * 与旧的 ArchiveAgent（低级 API：chat() 一次 + 手动解析 tool call）不同，
 * 这里由 LangChain4j 框架驱动完整的多轮循环：
 *   模型决策 -> 调用 @Tool(findSimilarQuestions / lookupKnowledgePoint) ->
 *   真实执行 -> 结果回喂模型 -> 再决策 -> ... -> 不再调工具时输出 StudyReply。
 *
 * 这就是"真 Agent"与"单轮结构化输出"的分界线：工具真执行、结果真回喂、下一步模型自主决定。
 *
 * 低自主护栏：所有工具只读；写库永远由 Java 在用户确认后执行，这里只出预览草稿。
 */
public interface StudyAgent {

    /** instruction 为动态 system prompt（含现有结构、模式、护栏、输出格式契约）。 */
    @SystemMessage("{{instruction}}")
    @UserMessage("用户本轮输入：{{message}}")
    StudyReply chat(
            @V("instruction") String instruction,
            @V("message") String message
    );

    /**
     * 工具方法在此以 default 形式声明仅用于让接口可见；
     * 真正实现由装配时 .tools(studyTools) 注入的 StudyTools 对象提供。
     * 这里不重复声明工具，避免与注入对象冲突。
     */
}
