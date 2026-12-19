package com.jayakumar.ai_assistant_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"auth-service.internal-api-token=context-only-dummy-value",
		"spring.security.oauth2.resourceserver.jwt.secret-key="
				+ "context-only-jwt-signing-key-not-for-production-2026"
})
class AiAssistantServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
