package com.learning.ExpenseTracker;

import com.learning.ExpenseTracker.config.DevDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExpenseTrackerApplicationTests extends AbstractIntegrationTest {

	@Autowired
	private ApplicationContext context;

	@Test
	void contextLoadsWithTestProfileAndInMemoryH2() {
		assertEquals(0, userRepository.count());
	}

	@Test
	void devSeederIsNotActiveOutsideDevProfile() {
		assertEquals(0, context.getBeanNamesForType(DevDataSeeder.class).length);
	}
}
