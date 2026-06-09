package com.tunisys.pfe2026.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * RestClient pointed at the Python FastAPI document-classifier sidecar.
 *
 * Notes on the request factory choice:
 *  - We use SimpleClientHttpRequestFactory (java.net.HttpURLConnection).
 *    It produces well-formed HTTP/1.1 frames that uvicorn accepts.
 *  - We tried JdkClientHttpRequestFactory first; uvicorn rejected its
 *    frames as "Invalid HTTP request received" on /predict.
 *
 * Notes on Content-Type:
 *  - We do NOT register `Content-Type: application/json` as a default
 *    header. The Jackson MessageConverter sets it when serializing the
 *    body — pre-registering it disables the serializer and the request
 *    arrives at uvicorn with an empty body (Pydantic then returns 422
 *    "Field required" on `body`).
 *
 * Read timeout is intentionally tight: this client sits on the
 * synchronous admin upload path; if the classifier is slow, we want to
 * fall back to manual selection quickly.
 */
@Configuration
@EnableConfigurationProperties(ClassifierProperties.class)
public class ClassifierConfig {

    public static final String API_KEY_HEADER = "X-API-Key";

    @Bean(name = "classifierRestClient")
    public RestClient classifierRestClient(ClassifierProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.getConnectTimeoutMs());
        factory.setReadTimeout(props.getReadTimeoutMs());

        return RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .defaultHeader(API_KEY_HEADER, props.getApiKey())
                .requestFactory(factory)
                .build();
    }
}
