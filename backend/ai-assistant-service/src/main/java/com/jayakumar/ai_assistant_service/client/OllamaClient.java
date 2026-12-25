package com.jayakumar.ai_assistant_service.client;

import java.net.http.HttpTimeoutException;
import java.net.SocketTimeoutException;
import java.util.List;

import com.jayakumar.ai_assistant_service.config.OllamaProperties;
import com.jayakumar.ai_assistant_service.dto.OllamaChatRequest;
import com.jayakumar.ai_assistant_service.dto.OllamaChatResponse;
import com.jayakumar.ai_assistant_service.dto.OllamaGenerationOptions;
import com.jayakumar.ai_assistant_service.dto.OllamaMessage;
import com.jayakumar.ai_assistant_service.exception.OllamaClientException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class OllamaClient {

    private final RestClient restClient;
    private final OllamaProperties properties;

    public OllamaClient(RestClient ollamaRestClient, OllamaProperties properties) {
        this.restClient = ollamaRestClient;
        this.properties = properties;
    }

    public OllamaChatResponse chat(List<OllamaMessage> messages) {
        return chat(
                messages,
                properties.isThink(),
                new OllamaGenerationOptions(properties.getNumPredict(), properties.getNumCtx()));
    }

    public OllamaChatResponse chat(
            List<OllamaMessage> messages,
            Boolean think,
            OllamaGenerationOptions options) {
        validateMessages(messages);

        try {
            OllamaChatResponse response = restClient.post()
                    .uri("/api/chat")
                    .body(new OllamaChatRequest(
                            properties.getModel(), messages, false, think, options))
                    .retrieve()
                    .body(OllamaChatResponse.class);

            if (!isValidResponse(response)) {
                throw new OllamaClientException(
                        "Ollama returned an empty or invalid response");
            }
            return response;

        } catch (RestClientResponseException exception) {
            throw new OllamaClientException(
                    "Ollama returned HTTP status "
                            + exception.getStatusCode().value(),
                    exception);

        } catch (ResourceAccessException exception) {
            if (isTimeout(exception)) {
                throw new OllamaClientException(
                        "Ollama request timed out", exception);
            }
            throw new OllamaClientException(
                    "Ollama server is unavailable", exception);

        } catch (RestClientException exception) {
            throw new OllamaClientException(
                    "Ollama returned an invalid response", exception);
        }
    }
    private static void validateMessages(List<OllamaMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            throw new IllegalArgumentException("At least one message is required");
        }
        if (messages.stream().anyMatch(message ->
                message == null
                        || !StringUtils.hasText(message.role())
                        || !StringUtils.hasText(message.content()))) {
            throw new IllegalArgumentException("Each message must have a role and content");
        }
    }

    private static boolean isValidResponse(OllamaChatResponse response) {
        return response != null
                && StringUtils.hasText(response.model())
                && response.message() != null
                && StringUtils.hasText(response.message().role())
                && StringUtils.hasText(response.message().content())
                && response.done() != null;
    }

    private static boolean isTimeout(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException
                    || cause instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
