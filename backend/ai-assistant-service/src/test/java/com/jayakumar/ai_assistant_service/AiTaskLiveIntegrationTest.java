package com.jayakumar.ai_assistant_service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "AI_ASSISTANT_LIVE_TEST", matches = "true")
class AiTaskLiveIntegrationTest {

    private static final String TEST_SECRET =
            "ai-assistant-test-signing-key-only-not-for-deployment-2026";

    @Value("${local.server.port}")
    private int port;

    @Test
    void acceptsAuthenticatedApiRequestAndReturnsOllamaResponse() throws Exception {
        AiTaskRequest request = new AiTaskRequest(
                "assistant",
                "Answer this simple arithmetic question with only the number.",
                null,
                "What is 2 + 2?",
                "text");

        long startTime = System.nanoTime();
        ResponseEntity<AiTaskResponse> response;
        try {
            response = RestClient.create()
                    .post()
                    .uri("http://localhost:" + port + "/api/ai/tasks")
                    .header("Authorization", "Bearer " + createToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toEntity(AiTaskResponse.class);
        } catch (RestClientResponseException exception) {
            printRequestTiming(exception.getStatusCode().value(), startTime);
            throw exception;
        }
        printRequestTiming(response.getStatusCode().value(), startTime);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().result()).isNotBlank();
        assertThat(response.getBody().model()).isEqualTo("qwen3:1.7b");
        assertThat(response.getBody().outputFormat()).isEqualTo("text");
    }

    private static void printRequestTiming(int status, long startTime) {
        long elapsedMillis = (System.nanoTime() - startTime) / 1_000_000;
        System.out.printf("AI live endpoint status=%d elapsedMs=%d%n", status, elapsedMillis);
    }

    private static String createToken() throws Exception {
        long issuedAt = System.currentTimeMillis() / 1000;
        String header = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = encode(
                "{\"sub\":\"local-e2e-test\",\"customerId\":12,\"iat\":" + issuedAt
                        + ",\"exp\":" + (issuedAt + 300) + "}");
        String signingInput = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII)));
        return signingInput + "." + signature;
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
