package com.jayakumar.ai_assistant_service.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;
import com.jayakumar.ai_assistant_service.dto.AiAssistantRequest;
import com.jayakumar.ai_assistant_service.dto.AiAssistantResponse;
import com.jayakumar.ai_assistant_service.service.AiAssistantService;
import com.jayakumar.ai_assistant_service.service.AiTaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "auth-service.internal-api-token=integration-test-only-token",
        "spring.security.oauth2.resourceserver.jwt.secret-key="
                + "ai-assistant-test-signing-key-only-not-for-deployment-2026"
})
@AutoConfigureMockMvc
class AiTaskSecurityIntegrationTest {

    private static final String TEST_SECRET =
            "ai-assistant-test-signing-key-only-not-for-deployment-2026";
    private static final String TASK_REQUEST = """
            {
              "role": "summarizer",
              "instructions": "Summarize briefly",
              "input": "Test input",
              "outputFormat": "text"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AiTaskService aiTaskService;

    @MockitoBean
    private AiAssistantService aiAssistantService;

    @Test
    void rejectsAssistantRequestsWithoutBearerToken() throws Exception {
        mockMvc.perform(post("/api/ai/assistant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How many orders do I have?"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsAssistantRequestWithValidBearerToken() throws Exception {
        AiAssistantRequest request =
                new AiAssistantRequest("How many orders do I have?");
        when(aiAssistantService.execute(request)).thenReturn(
                new AiAssistantResponse(
                        "No orders were returned.",
                        "qwen3:1.7b",
                        List.of("get_my_orders"),
                        List.of("MCP:get_my_orders")));

        mockMvc.perform(post("/api/ai/assistant")
                        .header("Authorization", "Bearer " + createToken(TEST_SECRET))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"How many orders do I have?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("No orders were returned."))
                .andExpect(jsonPath("$.toolsUsed[0]").value("get_my_orders"))
                .andExpect(jsonPath("$.sources[0]").value("MCP:get_my_orders"));

        verify(aiAssistantService).execute(request);
    }

    @Test
    void rejectsRequestsWithoutBearerToken() throws Exception {
        mockMvc.perform(post("/api/ai/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TASK_REQUEST))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsDocumentIngestionWithoutBearerToken() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "document text".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/ai/documents").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsDocumentIngestionTokenWithoutCustomerIdClaim() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "document text".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/ai/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + createToken(TEST_SECRET)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() throws Exception {
        String invalidToken = createToken("unrelated-test-key-with-more-than-32-bytes");

        mockMvc.perform(post("/api/ai/tasks")
                        .header("Authorization", "Bearer " + invalidToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TASK_REQUEST))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsValidAuthServiceStyleHs256BearerTokenWithoutCsrfToken() throws Exception {
        when(aiTaskService.executeTask(any(AiTaskRequest.class)))
                .thenReturn(new AiTaskResponse("Summary", "qwen3:1.7b", "text"));

        mockMvc.perform(post("/api/ai/tasks")
                        .header("Authorization", "Bearer " + createToken(TEST_SECRET))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TASK_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("Summary"))
                .andExpect(jsonPath("$.outputFormat").value("text"));

        verify(aiTaskService).executeTask(any(AiTaskRequest.class));
    }

    private static String createToken(String secret) throws Exception {
        long issuedAt = System.currentTimeMillis() / 1000;
        String header = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = encode(
                "{\"sub\":\"local-test\",\"iat\":" + issuedAt
                        + ",\"exp\":" + (issuedAt + 300) + "}");
        String signingInput = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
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
