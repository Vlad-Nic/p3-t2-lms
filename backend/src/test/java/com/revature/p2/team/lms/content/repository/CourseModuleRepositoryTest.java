package com.revature.p2.team.lms.content.repository;

import com.revature.p2.team.lms.content.domain.CourseModule;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
	    "spring.flyway.enabled=false",
	    "spring.jpa.hibernate.ddl-auto=create-drop"
	})
	@ActiveProfiles("test")
class CourseModuleRepositoryTest {

    @Autowired
    private CourseModuleRepository courseModuleRepository;

    @Test
    void saveAndRetrieveModule() {

        CourseModule module = new CourseModule(
            1L,
            "Java Fundamentals",
            "Introduction to Java",
            1,
            10L
        );

        CourseModule saved =
            courseModuleRepository.save(module);

        assertNotNull(saved.getId());

        assertEquals(
            "Java Fundamentals",
            saved.getTitle()
        );
    }

    @Test
    void retrieveModulesInPositionOrder() {

        CourseModule second = new CourseModule(
            1L,
            "Advanced Java",
            "Advanced concepts",
            2,
            10L
        );

        CourseModule first = new CourseModule(
            1L,
            "Java Basics",
            "Introduction",
            1,
            10L
        );

        courseModuleRepository.save(second);
        courseModuleRepository.save(first);

        List<CourseModule> modules =
            courseModuleRepository
                .findAllByCourseIdOrderByPositionAsc(1L);

        assertEquals(2, modules.size());

        assertEquals(
            "Java Basics",
            modules.get(0).getTitle()
        );

        assertEquals(
            "Advanced Java",
            modules.get(1).getTitle()
        );
    }
}
