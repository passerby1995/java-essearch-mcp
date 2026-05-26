package com.passerby.mcp.esmcp.tool;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.CountResponse;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ElasticsearchSearchTools {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final ElasticsearchClient client;
    private final ObjectMapper objectMapper;

    public ElasticsearchSearchTools(ElasticsearchClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    @McpTool(
            name = "es_search",
            description = "Search documents in an Elasticsearch index. Uses match_all for blank query, otherwise simple_query_string against the supplied fields or all fields.")
    public Map<String, Object> search(
            @McpToolParam(description = "Elasticsearch index name or pattern, for example logs-*", required = true) String index,
            @McpToolParam(description = "Search text. Supports simple query syntax such as error AND timeout. Blank means match_all.", required = false) String query,
            @McpToolParam(description = "Comma-separated field names. Blank searches all searchable fields.", required = false) String fields,
            @McpToolParam(description = "Number of hits to return. Values above 100 are capped.", required = false) Integer size,
            @McpToolParam(description = "Offset of the first hit to return.", required = false) Integer from,
            @McpToolParam(description = "Optional sort in the form field:asc or field:desc, for example @timestamp:desc.", required = false) String sort,
            @McpToolParam(description = "Optional comma-separated _source fields to include.", required = false) String sourceIncludes)
            throws IOException {

        SearchResponse<JsonData> response = client.search(request -> {
            request.index(index)
                    .query(buildSearchQuery(query, parseCsv(fields)))
                    .from(nonNegative(from))
                    .size(limitSize(size));

            List<String> includes = parseCsv(sourceIncludes);
            if (!includes.isEmpty()) {
                request.source(source -> source.filter(filter -> filter.includes(includes)));
            }

            SortSpec sortSpec = parseSort(sort);
            if (sortSpec != null) {
                request.sort(s -> s.field(f -> f.field(sortSpec.field()).order(sortSpec.order())));
            }

            return request;
        }, JsonData.class);

        return toSearchResult(response);
    }

    @McpTool(
            name = "es_raw_search",
            description = "Run a raw Elasticsearch Search API request body against an index. Use this for aggregations, filters, highlights, or advanced DSL.")
    public Map<String, Object> rawSearch(
            @McpToolParam(description = "Elasticsearch index name or pattern.", required = true) String index,
            @McpToolParam(description = "Raw Elasticsearch search request JSON body.", required = true) String requestJson)
            throws IOException {

        SearchResponse<JsonData> response = client.search(
                builder -> builder.index(index).withJson(new StringReader(requestJson)),
                JsonData.class);
        return toSearchResult(response);
    }

    @McpTool(name = "es_get_document", description = "Get one Elasticsearch document by index and id.")
    public Map<String, Object> getDocument(
            @McpToolParam(description = "Elasticsearch index name.", required = true) String index,
            @McpToolParam(description = "Document id.", required = true) String id)
            throws IOException {

        GetResponse<JsonData> response = client.get(request -> request.index(index).id(id), JsonData.class);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("found", response.found());
        result.put("index", response.index());
        result.put("id", response.id());
        result.put("version", response.version());
        result.put("source", response.source() == null ? null : jsonDataToObject(response.source()));
        return result;
    }

    @McpTool(name = "es_count", description = "Count Elasticsearch documents matching a query.")
    public Map<String, Object> count(
            @McpToolParam(description = "Elasticsearch index name or pattern.", required = true) String index,
            @McpToolParam(description = "Search text. Blank means match_all.", required = false) String query,
            @McpToolParam(description = "Comma-separated field names. Blank searches all searchable fields.", required = false) String fields)
            throws IOException {

        CountResponse response = client.count(request -> request
                .index(index)
                .query(buildSearchQuery(query, parseCsv(fields))));

        return Map.of("index", index, "count", response.count());
    }

    @McpTool(name = "es_index_mapping", description = "Read mappings for an Elasticsearch index or index pattern.")
    public Map<String, Object> indexMapping(
            @McpToolParam(description = "Elasticsearch index name or pattern.", required = true) String index)
            throws IOException {

        return jsonStringToMap(client.indices().getMapping(request -> request.index(index)).toString());
    }

    private Query buildSearchQuery(String query, List<String> fields) {
        if (!StringUtils.hasText(query)) {
            return Query.of(q -> q.matchAll(matchAll -> matchAll));
        }
        return Query.of(q -> q.simpleQueryString(simple -> {
            simple.query(query);
            if (fields.isEmpty()) {
                simple.fields("*");
            }
            else {
                simple.fields(fields);
            }
            return simple;
        }));
    }

    private Map<String, Object> toSearchResult(SearchResponse<JsonData> response) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("took", response.took());
        result.put("timedOut", response.timedOut());
        result.put("total", response.hits().total() == null ? null : response.hits().total().value());
        result.put("totalRelation", response.hits().total() == null ? null : response.hits().total().relation().jsonValue());
        result.put("maxScore", response.hits().maxScore());

        List<Map<String, Object>> hits = new ArrayList<>();
        for (Hit<JsonData> hit : response.hits().hits()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("index", hit.index());
            item.put("id", hit.id());
            item.put("score", hit.score());
            item.put("source", hit.source() == null ? null : jsonDataToObject(hit.source()));
            item.put("sort", hit.sort());
            item.put("highlight", hit.highlight());
            hits.add(item);
        }
        result.put("hits", hits);
        if (response.aggregations() != null && !response.aggregations().isEmpty()) {
            result.put("aggregations", response.aggregations());
        }
        return result;
    }

    private Object jsonDataToObject(JsonData jsonData) {
        return jsonData.to(Object.class);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> jsonStringToMap(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, Map.class);
    }

    private static List<String> parseCsv(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        return List.of(value.split(",")).stream()
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private static int limitSize(Integer size) {
        if (size == null) {
            return DEFAULT_SIZE;
        }
        return Math.min(Math.max(size, 1), MAX_SIZE);
    }

    private static int nonNegative(Integer value) {
        return value == null ? 0 : Math.max(value, 0);
    }

    private static SortSpec parseSort(String sort) {
        if (!StringUtils.hasText(sort)) {
            return null;
        }
        String[] parts = sort.trim().split(":", 2);
        String field = parts[0].trim();
        if (!StringUtils.hasText(field)) {
            return null;
        }
        SortOrder order = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()) ? SortOrder.Asc : SortOrder.Desc;
        return new SortSpec(field, order);
    }

    private record SortSpec(String field, SortOrder order) {
    }
}
