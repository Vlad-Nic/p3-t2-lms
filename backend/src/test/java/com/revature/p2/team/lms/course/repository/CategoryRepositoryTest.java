package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.model.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

// Same setup as CourseRepositoryTest: Flyway V1-V10 on H2 MySQL mode,
// Hibernate validates the mapping, and every test is rolled back.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CategoryRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void listsOnlyActiveCategoriesInNameOrder() {
        entityManager.persist(new Category("Java", null));
        entityManager.persist(new Category("Cloud", "AWS and Azure"));
        Category old = entityManager.persist(new Category("Old", null));
        old.deactivate();
        entityManager.flush();

        assertThat(categoryRepository.findByActiveTrueOrderByNameAsc())
                .extracting(Category::getName)
                .containsExactly("Cloud", "Java");
    }

    @Test
    void findsACategoryByNameIgnoringCaseEvenWhenInactive() {
        Category design = entityManager.persist(new Category("Design", null));
        design.deactivate();
        entityManager.flush();
        entityManager.clear();

        assertThat(categoryRepository.findByNameIgnoreCase("design"))
                .get()
                .satisfies(found -> assertThat(found.isActive()).isFalse());
        assertThat(categoryRepository.findByNameIgnoreCase("missing")).isEmpty();
    }
}
