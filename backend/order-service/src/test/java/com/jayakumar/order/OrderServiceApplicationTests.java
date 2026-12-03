package com.jayakumar.order;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"jwt.secret=phase-f-test-secret-with-at-least-32-bytes",
		"spring.datasource.url=jdbc:h2:mem:order_management_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
class OrderServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
