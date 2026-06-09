package com.tunisys.pfe2026.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class EmbeddingService {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${nomic.api.url}")
    private String apiUrl;

    @Value("${nomic.api.key}")
    private String apiKey;

    @Value("${nomic.api.model}")
    private String model;

    public float[] embed(String text) {
        if (text == null) throw new IllegalArgumentException("text is required");
        return embedAll(List.of(text), "search_document").get(0);
    }

    public float[] embedQuery(String text) {
        if (text == null) throw new IllegalArgumentException("text is required");
        return embedAll(List.of(text), "search_query").get(0);
    }

    public List<float[]> embedAll(List<String> texts) {
        return embedAll(texts, "search_document");
    }

    @SuppressWarnings("unchecked")
    private List<float[]> embedAll(List<String> texts, String taskType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        Map<String, Object> body = Map.of(
                "texts", texts,
                "model", model,
                "task_type", taskType,
                "long_text_mode", "mean",
                "max_tokens_per_text", 8192,
                "dimensionality", 768
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        Map<String, Object> response = restTemplate.postForObject(apiUrl, request, Map.class);

        List<List<Number>> embeddings = (List<List<Number>>) response.get("embeddings");
        List<float[]> results = new ArrayList<>();
        for (List<Number> embedding : embeddings) {
            float[] arr = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                arr[i] = embedding.get(i).floatValue();
            }
            results.add(arr);
        }
        return results;
    }
}
