package com.studyflow.config;

import com.studyflow.ai.StudyAgent;
import com.studyflow.ai.StudyTools;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 学习 Agent 装配：ChatModel + 真实工具 -> AiServices 多轮循环代理。
 *
 * 关键点：.tools(studyTools) 把只读工具注册给框架，
 * 框架负责"决策->执行工具->回喂->再决策"的完整循环，
 * maxToolCallingRoundTrips 限制最多轮数，防止死循环烧 token。
 */
@Configuration
public class AgentConfig {

    private static final Logger log = LoggerFactory.getLogger(AgentConfig.class);

    @Bean
    public ChatModel studyChatModel(AiProperties properties) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            log.warn("DEEPSEEK_API_KEY 未配置：学习 Agent 调用模型会失败");
        }
        OpenAiChatModel model = OpenAiChatModel.builder()
                .baseUrl(properties.getBaseUrl())
                .apiKey(properties.getApiKey())
                .modelName(properties.getModel())
                .temperature(properties.getTemperature())
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .build();
        log.info("学习 Agent ChatModel 就绪：model={}, baseUrl={}",
                properties.getModel(), properties.getBaseUrl());
        return model;
    }

    @Bean
    public StudyAgent studyAgent(ChatModel studyChatModel, StudyTools studyTools) {
        StudyAgent agent = AiServices.builder(StudyAgent.class)
                .chatModel(studyChatModel)
                .tools(studyTools)
                .maxToolCallingRoundTrips(6)
                .build();
        log.info("学习 Agent(AiServices 多轮循环) 装配完成，已注册只读工具：findSimilarQuestions / lookupKnowledgePoint");
        return agent;
    }
}
