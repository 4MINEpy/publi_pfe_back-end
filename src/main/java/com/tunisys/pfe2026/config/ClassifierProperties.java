package com.tunisys.pfe2026.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "classifier")
public class ClassifierProperties {

    private String baseUrl = "http://localhost:8000";
    private String apiKey = "change-me-in-production";
    private int connectTimeoutMs = 1500;
    private int readTimeoutMs = 2500;
    private int topK = 3;

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }

    public int getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(int readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }

    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
}
