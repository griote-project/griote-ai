package com.grioteproject.ai.api.mcp;

import com.grioteproject.ai.identity.CurrentUserProvider;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The tools the MCP server of Spring AI exposes at /mcp (Streamable HTTP), behind the same JWT as the API. */
@Configuration
class McpConfig {

    @Bean
    ToolCallbackProvider corpusTools(KnowledgeRetriever retriever, CurrentUserProvider users) {
        return MethodToolCallbackProvider.builder().toolObjects(new CorpusTools(retriever, users)).build();
    }
}
