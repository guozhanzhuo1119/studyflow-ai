package com.studyflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * LLM 配置：归档 Agent 改用 LangChain4j 在本地直连 DeepSeek（OpenAI 兼容协议），
 * 不再经过 Python studyflow-ai-service。
 */
@Component
@ConfigurationProperties(prefix = "studyflow.ai")
public class AiProperties {

    /** DeepSeek API Key（也可用 DEEPSEEK_API_KEY 环境变量注入） */
    private String apiKey = "";
    /** OpenAI 兼容网关地址 */
    private String baseUrl = "https://api.deepseek.com/v1";
    /** 模型名 */
    private String model = "deepseek-chat";
    /** 采样温度：归档意图识别要稳定，取低值 */
    private Double temperature = 0.2;
    /** 调用超时（秒） */
    private int timeoutSeconds = 120;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}
