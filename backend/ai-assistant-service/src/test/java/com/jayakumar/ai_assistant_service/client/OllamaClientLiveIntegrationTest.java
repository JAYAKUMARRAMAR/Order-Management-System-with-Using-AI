package com.jayakumar.ai_assistant_service.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.jayakumar.ai_assistant_service.config.OllamaProperties;
import com.jayakumar.ai_assistant_service.dto.OllamaChatResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaGenerationOptions;
import com.jayakumar.ai_assistant_service.dto.OllamaMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.StringUtils;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@EnabledIfEnvironmentVariable(named = "OLLAMA_LIVE_TEST", matches = "true")
class OllamaClientLiveIntegrationTest {

    @Autowired
    private OllamaClient ollamaClient;

    @Autowired
    private OllamaProperties ollamaProperties;

    @Test
    void sendsPromptToConfiguredOllamaModel() {
        OllamaChatResponse response = ollamaClient.chat(List.of(
                new OllamaMessage("user", "Reply exactly with: OLLAMA_LIVE_TEST_OK")),
                false,
                new OllamaGenerationOptions(32, 1024));

        assertNotNull(response);
        assertNotNull(response.message());
        assertTrue(StringUtils.hasText(response.message().content()));

        System.out.println("model=" + ollamaProperties.getModel());
        System.out.println("response=" + response.message().content());
    }
}
