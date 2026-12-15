package com.learning.ExpenseTracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Map;

@SpringBootApplication
public class ExpenseTrackerApplication {

	public static void main(String[] args) {
		SpringApplication app = new SpringApplication(ExpenseTrackerApplication.class);
		// Local development is the default profile; override with SPRING_PROFILES_ACTIVE.
		app.setDefaultProperties(Map.of("spring.profiles.default", "dev"));
		app.run(args);
	}

}
