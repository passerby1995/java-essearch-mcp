# Java Elasticsearch MCP Server

一个基于 Java/Spring Boot 的 Elasticsearch 检索 MCP 工具服务，默认通过 STDIO 暴露给 MCP 客户端。

## 工具

- `es_search`: 常规文本检索，支持 index/index pattern、query、fields、size、from、sort、sourceIncludes
- `es_raw_search`: 执行原始 Elasticsearch Search API JSON body，适合聚合、过滤、高亮等复杂 DSL
- `es_get_document`: 按 `_id` 获取单条文档
- `es_count`: 统计匹配文档数
- `es_index_mapping`: 查看索引 mapping

## 配置

通过环境变量配置 Elasticsearch：

```bash
export ES_URL=http://localhost:9200
export ES_USERNAME=elastic
export ES_PASSWORD=changeme
# 或者使用 API Key
export ES_API_KEY=base64-api-key
```

## 构建

```bash
mvn package
```

## 发布 npx 版本

1. 创建 GitHub 仓库 `passerby1995/java-essearch-mcp` 并推送代码。
2. 推送 `main` 分支会触发 CI，只做构建和检查，不会创建 Release：

```bash
git push -u origin main
```

3. 打 tag 并推送 tag 会触发 Release workflow，例如：

```bash
git tag v0.0.1
git push origin v0.0.1
```

4. Release workflow 会上传 `java-essearch-mcp-0.0.1.jar` 到 GitHub Release。
5. 如需自动发布 npm 包，在 GitHub 仓库的 `Settings -> Secrets and variables -> Actions` 中新增 `NPM_TOKEN`。未配置时可以手动发布：

```bash
cd npm
npm publish --access public
```

发布后即可在 MCP 客户端里使用 `npx -y @sunjunyao/es-mcp`。

## MCP 客户端配置示例

### npx 联网启动

发布 npm 包和 GitHub Release 后，可以像这样让 MCP 客户端通过 npx 拉取启动器，并由启动器下载 Java 服务 jar：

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

首次启动会从 `https://github.com/passerby1995/java-essearch-mcp/releases` 下载对应版本 jar，并缓存到本机。运行机器需要安装 Java 17+。

### 本地 jar 启动

```json
{
  "mcpServers": {
    "es-search": {
      "command": "java",
      "args": [
        "-jar",
        "/absolute/path/to/java-essearch-mcp/target/java-essearch-mcp-0.0.1-SNAPSHOT.jar"
      ],
      "env": {
        "ES_URL": "http://localhost:9200",
        "ES_USERNAME": "elastic",
        "ES_PASSWORD": "changeme"
      }
    }
  }
}
```

日志默认写入 `logs/java-essearch-mcp.log`，避免污染 STDIO MCP 协议输出。
