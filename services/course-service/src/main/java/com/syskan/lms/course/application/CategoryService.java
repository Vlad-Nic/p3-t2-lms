package com.syskan.lms.course.application;

import com.syskan.lms.course.domain.Category;
import com.syskan.lms.course.domain.CategoryExistsException;
import com.syskan.lms.course.domain.CategoryInUseException;
import com.syskan.lms.course.infrastructure.CategoryRepository;
import com.syskan.lms.course.infrastructure.CourseRepository;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Category use cases. Names are unique, ignoring upper/lower case.
// The controller allows only admins to call create and update.
@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categories;

    private final CourseRepository courses;

    public CategoryService(CategoryRepository categories, CourseRepository courses) {
        this.categories = categories;
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public Page<CategoryResponse> list(Pageable page) {
        return categories.findAll(page).map(CategoryResponse::from);
    }

    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().strip();
        if (categories.findByNameIgnoreCase(name).isPresent()) {
            throw new CategoryExistsException(name);
        }
        return save(new Category(name, clean(request.description())));
    }

    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = categories.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
        String name = request.name().strip();
        if (categories.findByNameIgnoreCase(name).filter(other -> !other.getId().equals(id)).isPresent()) {
            throw new CategoryExistsException(name);
        }
        category.change(name, clean(request.description()));
        return save(category);
    }

    public void delete(UUID id) {
        Category category = categories.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
        if (courses.existsByCategory_Id(id)) {
            throw new CategoryInUseException();
        }
        // The foreign key is the last guard if a course takes this category at the same moment.
        try {
            categories.delete(category);
            categories.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new CategoryInUseException();
        }
    }

    // The unique key is the last guard when two admins save the same name at once.
    private CategoryResponse save(Category category) {
        try {
            return CategoryResponse.from(categories.saveAndFlush(category));
        } catch (DataIntegrityViolationException ex) {
            throw new CategoryExistsException(category.getName());
        }
    }

    private static String clean(String description) {
        return description == null || description.isBlank() ? null : description.strip();
    }
}
