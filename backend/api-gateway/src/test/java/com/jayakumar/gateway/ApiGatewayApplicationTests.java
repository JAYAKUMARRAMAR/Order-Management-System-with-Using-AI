package com.jayakumar.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties =
		"spring.security.oauth2.resourceserver.jwt.secret-key=phase-f1-test-secret-with-at-least-32-bytes")
class ApiGatewayApplicationTests {

	@Test
	void contextLoads() {
	}

}
