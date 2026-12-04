package com.jayakumar.ai_assistant_service.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.jayakumar.ai_assistant_service.client.OllamaClient;
import com.jayakumar.ai_assistant_service.config.OllamaProperties;
import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaChatResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaMessage;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class AiTaskServiceImpl implements AiTaskService {

    private static final Set<String> SUPPORTED_OUTPUT_FORMATS =
            Set.of("text", "markdown", "json");

    private final Validator validator;
    private final PromptBuilder promptBuilder;
    private final OllamaClient ollamaClient;
    private final OllamaProperties ollamaProperties;
    private final ObjectMapper objectMapper;

    public AiTaskServiceImpl(
            Validator validator,
            PromptBuilder promptBuilder,
            OllamaClient ollamaClient,
            OllamaProperties ollamaProperties,
            ObjectMapper objectMapper) {
        this.validator = validator;
        this.promptBuilder = promptBuilder;
        this.ollamaClient = ollamaClient;
        this.ollamaProperties = ollamaProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiTaskResponse executeTask(AiTaskRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Task request is required");
        }
        validateRequest(request);
        if (!SUPPORTED_OUTPUT_FORMATS.contains(request.outputFormat())) {
            throw new IllegalArgumentException("Unsupported output format");
        }

        List<OllamaMessage> messages = promptBuilder.buildMessages(request);
        OllamaChatResponse chatResponse = ollamaClient.chat(messages);
        if (chatResponse == null
                || chatResponse.message() == null
                || !StringUtils.hasText(chatResponse.message().content())) {
            throw new IllegalStateException("Ollama returned an empty response");
        }

        String result = chatResponse.message().content();
        if ("json".equals(request.outputFormat())) {
            validateJson(result);
        }

        return new AiTaskResponse(
                result,
                ollamaProperties.getModel(),
                request.outputFormat());
    }

    private void validateRequest(AiTaskRequest request) {
        Set<ConstraintViolation<?>> violations = new HashSet<>(validator.validate(request));
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private void validateJson(String result) {
        try {
            objectMapper.readTree(result);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException(
                    "Ollama returned invalid JSON for the requested output format",
                    exception);
        }
    }
}
