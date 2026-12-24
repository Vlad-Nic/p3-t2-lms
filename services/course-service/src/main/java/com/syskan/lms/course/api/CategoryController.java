package com.syskan.lms.course.api;

import com.syskan.lms.course.application.CategoryRequest;
import com.syskan.lms.course.application.CategoryResponse;
import com.syskan.lms.course.application.CategoryService;
import com.syskan.lms.course.application.CourseAccessException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Any signed-in user can list categories; only an admin can add, change or delete them.
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final CategoryService service;
    private final GatewayUser user;

    public CategoryController(CategoryService service, GatewayUser user) {
        this.service = service;
        this.user = user;
    }

    @GetMapping
    public PageResponse<CategoryResponse> list(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        user.requireReader();
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid paging");
        }
        return PageResponse.from(service.list(PageRequest.of(page, size, Sort.by("name").and(Sort.by("id")))));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest body) {
        requireAdmin();
        return service.create(body);
    }

    @PutMapping("/{id}")
    public CategoryResponse update(@PathVariable UUID id, @Valid @RequestBody CategoryRequest body) {
        requireAdmin();
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        requireAdmin();
        service.delete(id);
    }

    private void requireAdmin() {
        if (!user.writer().admin()) {
            throw new CourseAccessException("FORBIDDEN", "Admin required");
        }
    }
}
