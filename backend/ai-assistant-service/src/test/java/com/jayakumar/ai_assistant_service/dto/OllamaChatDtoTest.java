package com.jayakumar.ai_assistant_service.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class OllamaChatDtoTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void mapsChatRequestToOllamaJson() throws Exception {
        OllamaChatRequest request = new OllamaChatRequest(
                "qwen3:1.7b",
                List.of(new OllamaMessage("user", "Summarize this task")),
                false);

        String json = jsonMapper.writeValueAsString(request);

        assertEquals(
                "{\"model\":\"qwen3:1.7b\",\"messages\":[{\"role\":\"user\","
                        + "\"content\":\"Summarize this task\"}],\"stream\":false}",
                json);
    }

    @Test
    void mapsOptionalChatControlsToOllamaJson() throws Exception {
        OllamaChatRequest request = new OllamaChatRequest(
                "qwen3:1.7b",
                List.of(new OllamaMessage("user", "Reply exactly")),
                false,
                false,
                new OllamaGenerationOptions(32));

        String json = jsonMapper.writeValueAsString(request);

        assertEquals(
                "{\"model\":\"qwen3:1.7b\",\"messages\":[{\"role\":\"user\","
                        + "\"content\":\"Reply exactly\"}],\"stream\":false,"
                        + "\"think\":false,\"options\":{\"num_predict\":32}}",
                json);
    }

    @Test
    void mapsOllamaJsonToChatResponse() throws Exception {
        String json = """
                {
                  "model": "qwen3:1.7b",
                  "message": {
                    "role": "assistant",
                    "content": "Task summary"
                  },
                  "done": true
                }
                """;

        OllamaChatResponse response = jsonMapper.readValue(json, OllamaChatResponse.class);

        assertEquals("qwen3:1.7b", response.model());
        assertEquals("assistant", response.message().role());
        assertEquals("Task summary", response.message().content());
        assertEquals(Boolean.TRUE, response.done());
    }
}
