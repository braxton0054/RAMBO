package com.example.rambo;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

	@GetMapping("/")
	public Map<String, String> hello() {
		return Map.of(
				"message", "Java 25 + Spring Boot 4 is running",
				"java", System.getProperty("java.version"),
				"vendor", System.getProperty("java.vendor"));
	}

}
