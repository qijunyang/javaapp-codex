package com.demo.javaappcodex.health;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthControllerTest {

	@Test
	void reportsUp() {
		assertEquals(Map.of("status", "UP"), new HealthController().health());
	}
}
