package com.passerby.mcp.esmcp.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "elasticsearch")
public record ElasticsearchProperties(
        String url,
        String username,
        String password,
        String apiKey,
        Duration connectTimeout,
        Duration socketTimeout) {
}
