package com.jayakumar.ai_assistant_service.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;
import com.jayakumar.ai_assistant_service.exception.OllamaClientException;
import com.jayakumar.ai_assistant_service.service.AiTaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.ResourceAccessException;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(controllers = AiTaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class AiTaskControllerTest {

    private static final String TASKS_URL = "/api/ai/tasks";
    private static final AiTaskRequest VALID_REQUEST = new AiTaskRequest(
            "summarizer",
            "Summarize the supplied material.",
            "Be concise.",
            "Source material.",
            "markdown");
    private static final AiTaskResponse TASK_RESPONSE = new AiTaskResponse(
            "A concise summary.",
            "qwen3:1.7b",
            "markdown");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AiTaskService aiTaskService;

    @Test
    void validRequestReturnsResponseAndExecutesServiceOnce() throws Exception {
        when(aiTaskService.executeTask(VALID_REQUEST)).thenReturn(TASK_RESPONSE);

        mockMvc.perform(post(TASKS_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(VALID_REQUEST)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result").value("A concise summary."))
                .andExpect(jsonPath("$.model").value("qwen3:1.7b"))
                .andExpect(jsonPath("$.outputFormat").value("markdown"));

        verify(aiTaskService, times(1)).executeTask(VALID_REQUEST);
    }

    @Test
    void unsupportedMethodReturnsMethodNotAllowed() throws Exception {
        MvcResult result = mockMvc.perform(get(TASKS_URL))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("HTTP method is not supported for this endpoint"))
                .andReturn();

        assertSafeErrorBody(result);
        verifyNoInteractions(aiTaskService);
    }

    @Test
    void missingRequiredFieldsReturnBadRequest() throws Exception {
        AiTaskRequest invalidRequest = new AiTaskRequest("", " ", null, null, "");

        MvcResult result = mockMvc.perform(post(TASKS_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.role").value("Role is required"))
                .andExpect(jsonPath("$.fieldErrors.instructions").value("Instructions are required"))
                .andExpect(jsonPath("$.fieldErrors.input").value("Input is required"))
                .andExpect(jsonPath("$.fieldErrors.outputFormat").value("Output format is required"))
                .andReturn();

        assertSafeErrorBody(result);
        verifyNoInteractions(aiTaskService);
    }

    @Test
    void invalidFieldLengthsReturnBadRequest() throws Exception {
        AiTaskRequest invalidRequest = new AiTaskRequest(
                "r".repeat(101),
                "i".repeat(4001),
                "c".repeat(4001),
                "x".repeat(10001),
                "f".repeat(21));

        MvcResult result = mockMvc.perform(post(TASKS_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.role").exists())
                .andExpect(jsonPath("$.fieldErrors.instructions").exists())
                .andExpect(jsonPath("$.fieldErrors.constraints").exists())
                .andExpect(jsonPath("$.fieldErrors.input").exists())
                .andExpect(jsonPath("$.fieldErrors.outputFormat").exists())
                .andReturn();

        assertSafeErrorBody(result);
        verifyNoInteractions(aiTaskService);
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        MvcResult result = mockMvc.perform(post(TASKS_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"))
                .andReturn();

        assertSafeErrorBody(result);
        verifyNoInteractions(aiTaskService);
    }

    @Test
    void timeoutMapsToGatewayTimeoutWithoutExposingCause() throws Exception {
        OllamaClientException failure = new OllamaClientException(
                "private timeout detail",
                new ResourceAccessException(
                        "http://localhost:11434",
                        new HttpTimeoutException("private timeout detail")));
        when(aiTaskService.executeTask(any(AiTaskRequest.class))).thenThrow(failure);

        MvcResult result = postValidRequest()
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_TIMEOUT"))
                .andReturn();

        assertSafeErrorBody(result);
    }

    @Test
    void connectionFailureMapsToServiceUnavailableWithoutExposingCause() throws Exception {
        OllamaClientException failure = new OllamaClientException(
                "private connection detail",
                new ResourceAccessException(
                        "http://localhost:11434",
                        new ConnectException("super-secret-password")));
        when(aiTaskService.executeTask(any(AiTaskRequest.class))).thenThrow(failure);

        MvcResult result = postValidRequest()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_UNAVAILABLE"))
                .andReturn();

        assertSafeErrorBody(result);
    }

    @Test
    void genericOllamaFailureMapsToBadGatewayWithoutExposingMessage() throws Exception {
        when(aiTaskService.executeTask(any(AiTaskRequest.class)))
                .thenThrow(new OllamaClientException("private upstream response detail"));

        MvcResult result = postValidRequest()
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_ERROR"))
                .andReturn();

        assertSafeErrorBody(result);
    }

    @Test
    void unexpectedExceptionReturnsInternalServerErrorWithoutSensitiveDetails()
            throws Exception {
        when(aiTaskService.executeTask(any(AiTaskRequest.class)))
                .thenThrow(new IllegalStateException(
                        "http://private-host:11434 credential=super-secret-password"));

        MvcResult result = postValidRequest()
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andReturn();

        assertSafeErrorBody(result);
    }

    private ResultActions postValidRequest() throws Exception {
        return mockMvc.perform(post(TASKS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(VALID_REQUEST)));
    }

    private static void assertSafeErrorBody(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        assertFalse(body.contains("java.lang."));
        assertFalse(body.contains("\tat "));
        assertFalse(body.contains("stackTrace"));
        assertFalse(body.contains("localhost:11434"));
        assertFalse(body.contains("private-host"));
        assertFalse(body.contains("super-secret-password"));
        assertFalse(body.contains("private timeout detail"));
        assertFalse(body.contains("private connection detail"));
        assertFalse(body.contains("private upstream response detail"));
    }
}
