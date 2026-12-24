package com.syskan.lms.course.infrastructure;

import com.syskan.lms.course.domain.Category;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data writes the SQL for us from the method names.
// JpaRepository<Category, UUID> = rows of Category whose id is a UUID
// (it already has save, findById, findAll, delete...).
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    // SELECT ... FROM categories WHERE name = ?
    Optional<Category> findByName(String name);

    Optional<Category> findByNameIgnoreCase(String name);
}
