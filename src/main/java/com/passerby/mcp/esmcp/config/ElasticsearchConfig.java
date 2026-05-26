package com.passerby.mcp.esmcp.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.ElasticsearchTransport;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.nio.client.HttpAsyncClientBuilder;
import org.apache.http.message.BasicHeader;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
public class ElasticsearchConfig {

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    @Bean
    RestClient elasticsearchRestClient(ElasticsearchProperties properties) {
        RestClientBuilder builder = RestClient.builder(HttpHost.create(properties.url()))
                .setRequestConfigCallback(requestConfig -> requestConfig
                        .setConnectTimeout(Math.toIntExact(properties.connectTimeout().toMillis()))
                        .setSocketTimeout(Math.toIntExact(properties.socketTimeout().toMillis())));

        if (StringUtils.hasText(properties.apiKey())) {
            builder.setDefaultHeaders(new Header[] {
                    new BasicHeader("Authorization", "ApiKey " + properties.apiKey())
            });
        }
        else if (StringUtils.hasText(properties.username())) {
            BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
            credentialsProvider.setCredentials(
                    new AuthScope(null, -1),
                    new UsernamePasswordCredentials(properties.username(), nullToEmpty(properties.password())));
            builder.setHttpClientConfigCallback(httpClientBuilder -> configureCredentials(httpClientBuilder, credentialsProvider));
        }

        return builder.build();
    }

    @Bean
    ElasticsearchTransport elasticsearchTransport(RestClient restClient) {
        return new RestClientTransport(restClient, new JacksonJsonpMapper());
    }

    @Bean
    ElasticsearchClient elasticsearchClient(ElasticsearchTransport transport) {
        return new ElasticsearchClient(transport);
    }

    private static HttpAsyncClientBuilder configureCredentials(
            HttpAsyncClientBuilder builder,
            BasicCredentialsProvider credentialsProvider) {
        return builder.setDefaultCredentialsProvider(credentialsProvider);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
