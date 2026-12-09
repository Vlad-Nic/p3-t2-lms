package com.revature.p2.team.lms;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class LmsApplicationTests {

	@Test
	void contextLoads() {
		// Passing means: config binds, Flyway migrates H2, and the Spring context starts.
	}

	@Test
	void mainDelegatesToSpringApplication() {
		// Mock the static SpringApplication.run so main() is covered without starting a second app.
		try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
			LmsApplication.main(new String[] {});
			spring.verify(() -> SpringApplication.run(eq(LmsApplication.class), any(String[].class)));
		}
	}
}
