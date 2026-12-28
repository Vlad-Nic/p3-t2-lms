package com.syskan.lms.course.api;

import com.syskan.lms.course.application.*;
import jakarta.validation.Valid;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {
    private final CourseService service;
    private final GatewayUser user;

    public CourseController(CourseService service, GatewayUser user) {
        this.service = service;
        this.user = user;
    }

    @GetMapping
    public PageResponse<CourseResponse> search(@RequestParam(defaultValue = "") String q,
                                               @RequestParam(required = false) UUID categoryId, @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "title,asc") String sort) {
        user.requireReader();
        String[] order = sort.split(",", -1);
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE
                || order.length > 2
                || !Set.of("title", "publishedAt", "createdAt").contains(order[0])) {
            throw new IllegalArgumentException("Invalid paging or sort");
        }
        Sort.Direction direction = order.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromString(order[1]);
        // A unique tie-breaker keeps equally named courses in a consistent order across pages.
        Sort sorting = Sort.by(direction, order[0]).and(Sort.by("id"));
        return PageResponse.from(service.search(q, categoryId, PageRequest.of(page, size, sorting)));
    }

    // Trainers see their own courses, admins every course. Learners get 403.
    @GetMapping("/manage")
    public PageResponse<CourseResponse> manage(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        CourseActor actor = user.writer();
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid paging");
        }
        Sort sorting = Sort.by("title").and(Sort.by("id"));
        return PageResponse.from(service.manageable(actor, PageRequest.of(page, size, sorting)));
    }

    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable UUID id) {
        return service.getCourse(user.reader(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(@Valid @RequestBody CreateCourseRequest body) {
        return service.createCourse(user.writer(), body);
    }

    @PutMapping("/{id}")
    public CourseResponse edit(@PathVariable UUID id, @Valid @RequestBody UpdateCourseRequest body) {
        return service.updateCourse(user.writer(), id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.deleteCourse(user.writer(), id);
    }

    @PatchMapping("/{id}/publish")
    public CourseResponse publish(@PathVariable UUID id) {
        return service.publishCourse(user.writer(), id);
    }

    @PatchMapping("/{id}/archive")
    public CourseResponse archive(@PathVariable UUID id) {
        return service.archiveCourse(user.writer(), id);
    }
}
