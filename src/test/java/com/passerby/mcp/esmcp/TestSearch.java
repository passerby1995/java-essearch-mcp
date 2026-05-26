package com.passerby.mcp.esmcp;

import com.passerby.mcp.esmcp.tool.ElasticsearchSearchTools;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.IOException;
import java.util.Map;

/**
 * @Author: sunjunyao
 * @Date: 2026/5/26 00:12
 * @Descrpition:
 */

@RunWith(SpringRunner.class)
@Slf4j
@SpringBootTest
@Ignore("Requires a local Elasticsearch instance and test index.")
public class TestSearch {
    @Resource
    ElasticsearchSearchTools elasticsearchSearchTools;

    @Test
    public void testSearch() throws IOException {
        Map<String, Object> count = elasticsearchSearchTools.count("group-buy-market-log-2026.03.31", "", "");
        count.forEach((k, v) -> {
            System.out.printf("%s: %s\n", k, v);
        });
    }
}
