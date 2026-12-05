package com.jayakumar.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.beans.factory.annotation.Autowired;

@SpringBootTest(properties =
		"spring.security.oauth2.resourceserver.jwt.secret-key=phase-f1-test-secret-with-at-least-32-bytes")
class ApiGatewayApplicationTests {

	@Autowired
	private RouteLocator routeLocator;

	@Test
	void contextLoads() {
	}

	@Test
	void routesAiAssistantRequestsWithExtendedResponseTimeout() {
		Route route = routeLocator.getRoutes()
				.filter(candidate -> candidate.getId().equals("ai-assistant-service"))
				.blockFirst();

		assertThat(route).isNotNull();
		assertThat(route.getUri()).isEqualTo(URI.create("http://localhost:8085"));
		assertThat(String.valueOf(route.getMetadata().get("response-timeout")))
				.isEqualTo("300000");
	}

}
