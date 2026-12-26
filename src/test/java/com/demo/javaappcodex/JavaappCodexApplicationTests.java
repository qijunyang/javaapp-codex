package com.demo.javaappcodex;


import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class JavaappCodexApplicationTests {

	@Test
	void schedulingDisabled(ApplicationContext context) {
		assertTrue(context.containsBean("reportService"));
		assertFalse(context.containsBean("reportScheduler"));
	}

}
