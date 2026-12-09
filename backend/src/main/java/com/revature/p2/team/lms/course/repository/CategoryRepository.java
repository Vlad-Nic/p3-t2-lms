package com.revature.p2.team.lms.course.repository;

import com.revature.p2.team.lms.course.model.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

// Reads and saves course_categories rows. Spring Data writes the SQL from the
// method names. Business rules (who may edit, conflicts) belong in the service.
public interface CategoryRepository extends JpaRepository<Category, Long> {

    // Categories shown to users: active only, in A-Z order.
    List<Category> findByActiveTrueOrderByNameAsc();

    // Finds a category by name, active or not. The name is unique, so the
    // service can reactivate a soft-deleted one instead of inserting a duplicate.
    Optional<Category> findByNameIgnoreCase(String name);

    // One page of active categories for the catalogue filter (Step 17).
    // The sort order comes from the Pageable the service builds.
    Page<Category> findByActiveTrue(Pageable pageable);
}
