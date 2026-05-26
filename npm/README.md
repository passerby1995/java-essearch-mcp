# @sunjunyao/es-mcp

npx launcher for the Java Elasticsearch MCP stdio server.

## MCP client configuration

```json
{
  "mcpServers": {
    "es-search": {
      "command": "npx",
      "args": [
        "-y",
        "@sunjunyao/es-mcp"
      ],
      "env": {
        "ES_HOST": "http://127.0.0.1:9200",
        "ES_API_KEY": "your-api-key",
        "OTEL_SDK_DISABLED": "true",
        "NODE_OPTIONS": "--no-warnings"
      }
    }
  }
}
```

The launcher requires Java 17 or newer. On first run, it downloads the matching Java server jar from GitHub Releases and caches it locally.

## Environment variables

- `ES_HOST` or `ES_URL`: Elasticsearch endpoint.
- `ES_USERNAME` and `ES_PASSWORD`: basic auth credentials.
- `ES_API_KEY`: Elasticsearch API key.
- `ES_MCP_CACHE_DIR`: optional jar cache directory.
- `ES_MCP_JAR_URL`: optional override for the jar download URL.
- `ES_MCP_REPOSITORY`: optional GitHub repository override, default `passerby1995/java-essearch-mcp`.
- `ES_MCP_VERSION`: optional server version override.
