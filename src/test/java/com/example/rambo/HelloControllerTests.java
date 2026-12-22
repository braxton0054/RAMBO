package com.example.rambo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HelloControllerTests {

	@Test
	void helloReturnsRunningMessage() {
		var body = new HelloController().hello();
		assertEquals("Java 25 + Spring Boot 4 is running", body.get("message"));
	}

}
