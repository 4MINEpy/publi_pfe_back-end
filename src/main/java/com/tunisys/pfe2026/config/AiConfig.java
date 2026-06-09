package com.tunisys.pfe2026.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import dev.langchain4j.model.openai.OpenAiChatModel;



@Configuration
public class AiConfig {
    @Value("${langchain4j.groq.api-key}")
    private String apiKey;
    @Bean
    public OpenAiChatModel chatModel() {
        return OpenAiChatModel.builder()
                .baseUrl("https://api.groq.com/openai/v1")
                .apiKey(apiKey)
                .modelName("openai/gpt-oss-120b")
                // Output budget chosen to fit Groq's free-tier (on_demand) per-minute window.
                // Groq counts `prompt_tokens + max_completion_tokens` against the 8k TPM ceiling.
                // With the multi-category RAG prompt running ~3-4k input tokens, capping the
                // completion at ~3500 keeps every request under the limit (3.5k + ~3.5k ≈ 7k).
                // Trade-off: long study templates may truncate mid-output — the frontend parser
                // recovers what it can and shows a "saved N of M sections" warning. Bump this
                // back up to 16384 once you upgrade to Groq Dev Tier (200k+ TPM).
                .maxTokens(3500)
                // Long completions can take ~60s on Groq; default 60s read timeout sometimes
                // bites just before the model finishes. Two minutes is safe.
                .timeout(Duration.ofMinutes(2))
                .build();
    }

}
