package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.course.dto.CategoryResponse;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Category rules (Step 19). Only admins reach these methods: the controller
// has @PreAuthorize("hasRole('ADMIN')").
//  - Names are unique, ignoring upper/lower case.
//  - Creating a name that was soft-deleted earlier brings that row back,
//    because the database keeps names unique even for deleted rows.
//  - A category still used by an active course cannot be deleted (409).
@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CourseRepository courseRepository;
    private final CurrentUser currentUser;

    public CategoryService(CategoryRepository categoryRepository,
                           CourseRepository courseRepository,
                           CurrentUser currentUser) {
        this.categoryRepository = categoryRepository;
        this.courseRepository = courseRepository;
        this.currentUser = currentUser;
    }

    public CategoryResponse create(String name, String description) {
        String cleaned = name.trim();
        Category category = categoryRepository.findByNameIgnoreCase(cleaned).orElse(null);
        if (category != null && category.isActive()) {
            throw nameTaken(cleaned);
        }
        if (category == null) {
            category = new Category(cleaned, blankToNull(description));
        } else {
            // A soft-deleted category with this name: reuse the row.
            category.setName(cleaned);
            category.setDescription(blankToNull(description));
            category.reactivate();
        }
        return save(category);
    }

    public CategoryResponse update(Long categoryId, String name, String description) {
        Category category = activeCategory(categoryId);
        String cleaned = name.trim();
        categoryRepository.findByNameIgnoreCase(cleaned)
                .filter(other -> !other.getId().equals(categoryId))
                .ifPresent(other -> {
                    throw nameTaken(cleaned);
                });
        category.setName(cleaned);
        category.setDescription(blankToNull(description));
        return save(category);
    }

    public void softDelete(Long categoryId) {
        Category category = activeCategory(categoryId);
        long inUse = courseRepository.countByCategory_IdAndActiveTrue(categoryId);
        if (inUse > 0) {
            throw new ConflictException("CATEGORY_IN_USE",
                    "Category is used by " + inUse + " course(s). Move them to another category first");
        }
        category.deactivate();
        save(category);
    }

    // ---------- helpers ----------

    private Category activeCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .filter(Category::isActive)
                .orElseThrow(() -> new NotFoundException("Category " + categoryId + " was not found"));
    }

    private CategoryResponse save(Category category) {
        category.recordChangeBy(currentUser.find().map(AuthenticatedUser::email).orElse("system"));
        Category saved = categoryRepository.save(category);
        return new CategoryResponse(saved.getId(), saved.getName());
    }

    private static ConflictException nameTaken(String name) {
        return new ConflictException("CATEGORY_EXISTS", "A category named '" + name + "' already exists");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
