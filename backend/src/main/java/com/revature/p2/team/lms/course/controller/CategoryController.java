package com.revature.p2.team.lms.course.controller;

import com.revature.p2.team.lms.course.dto.CategoryRequest;
import com.revature.p2.team.lms.course.dto.CategoryResponse;
import com.revature.p2.team.lms.course.dto.PageResponse;
import com.revature.p2.team.lms.course.service.CategoryService;
import com.revature.p2.team.lms.course.service.CourseQueryService;
import com.revature.p2.team.lms.common.exceptions.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Categories. Listing (Step 17) is for any logged-in user (catalogue filter).
// Creating, renaming and deleting (Step 19) is for admins only.
// Step 21: Swagger descriptions only; behavior is unchanged.
@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Course categories (M2)", description = "List for every logged-in user; add, rename and delete for admins.")
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid JWT (UNAUTHORIZED)",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class CategoryController {

    private final CourseQueryService queryService;
    private final CategoryService categoryService;

    public CategoryController(CourseQueryService queryService, CategoryService categoryService) {
        this.queryService = queryService;
        this.categoryService = categoryService;
    }

    // GET /api/v1/categories?page=0&size=100 -> active categories, A-Z.
    @Operation(summary = "List active categories (A-Z)")
    @ApiResponse(responseCode = "200", description = "One page of categories")
    @ApiResponse(responseCode = "400", description = "Bad page or size (INVALID_PAGE / INVALID_PARAMETER)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @GetMapping
    public PageResponse<CategoryResponse> listCategories(
            @Parameter(description = "Page number, starting at 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Categories per page") @RequestParam(defaultValue = "20") int size) {
        return queryService.listCategories(page, size);
    }

    // 201; 409 CATEGORY_EXISTS when the name is already used.
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a category (admin only)")
    @ApiResponse(responseCode = "201", description = "The new category")
    @ApiResponse(responseCode = "400", description = "Blank or too-long name/description (VALIDATION_FAILED with fieldErrors) or bad JSON (MALFORMED_REQUEST)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Only admins can change categories (FORBIDDEN)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "The name is already used (CATEGORY_EXISTS)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return categoryService.create(request.name(), request.description());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Rename a category or change its description (admin only)")
    @ApiResponse(responseCode = "200", description = "The updated category")
    @ApiResponse(responseCode = "400", description = "Blank or too-long name/description (VALIDATION_FAILED with fieldErrors) or bad JSON (MALFORMED_REQUEST)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Only admins can change categories (FORBIDDEN)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Category not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "The name is already used (CATEGORY_EXISTS)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{categoryId}")
    public CategoryResponse update(@PathVariable Long categoryId, @Valid @RequestBody CategoryRequest request) {
        return categoryService.update(categoryId, request.name(), request.description());
    }

    // 204; 409 CATEGORY_IN_USE while an active course still uses it.
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a category (soft delete, admin only)")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only admins can change categories (FORBIDDEN)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Category not found (NOT_FOUND)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "An active course still uses it (CATEGORY_IN_USE)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void softDelete(@PathVariable Long categoryId) {
        categoryService.softDelete(categoryId);
    }
}
