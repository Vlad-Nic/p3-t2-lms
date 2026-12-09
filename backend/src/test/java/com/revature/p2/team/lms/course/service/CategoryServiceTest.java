package com.revature.p2.team.lms.course.service;

import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.AuthenticatedUser;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.course.dto.CategoryResponse;
import com.revature.p2.team.lms.course.model.Category;
import com.revature.p2.team.lms.course.repository.CategoryRepository;
import com.revature.p2.team.lms.course.repository.CourseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the Step 19 category rules: unique names, reusing a
// soft-deleted name, and refusing to delete a category that is in use.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CategoryServiceTest {

    @Mock private CategoryRepository categoryRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private CurrentUser currentUser;

    @InjectMocks private CategoryService service;

    @BeforeEach
    void setUp() {
        when(categoryRepository.save(any(Category.class))).thenAnswer(call -> {
            Category saved = call.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", 50L);
            }
            return saved;
        });
        when(categoryRepository.findByNameIgnoreCase(any())).thenReturn(Optional.empty());
        when(currentUser.find()).thenReturn(Optional.of(
                new AuthenticatedUser(1L, "admin@lms.dev", Set.of(RoleName.ADMIN))));
    }

    private Category existing(long id, String name, boolean active) {
        Category category = new Category(name, "old");
        ReflectionTestUtils.setField(category, "id", id);
        if (!active) {
            category.deactivate();
        }
        when(categoryRepository.findById(id)).thenReturn(Optional.of(category));
        when(categoryRepository.findByNameIgnoreCase(name.toLowerCase())).thenReturn(Optional.of(category));
        return category;
    }

    @Test
    void createTrimsTheNameStoresABlankDescriptionAsEmptyAndRecordsWho() {
        CategoryResponse created = service.create("  Cloud ", "   ");

        ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).save(saved.capture());
        assertThat(created).isEqualTo(new CategoryResponse(50L, "Cloud"));
        assertThat(saved.getValue().getDescription()).isNull();
        assertThat(saved.getValue().getCreatedBy()).isEqualTo("admin@lms.dev");
    }

    @Test
    void createRefusesANameThatIsAlreadyActive() {
        existing(3L, "java", true);

        assertThatThrownBy(() -> service.create("java", null))
                .isInstanceOfSatisfying(ConflictException.class,
                        error -> assertThat(error.getCode()).isEqualTo("CATEGORY_EXISTS"));
    }

    @Test
    void createBringsBackASoftDeletedCategoryWithTheSameName() {
        Category old = existing(3L, "java", false);
        when(currentUser.find()).thenReturn(Optional.empty());

        CategoryResponse created = service.create("java", " Back again ");

        assertThat(created.id()).isEqualTo(3L);
        assertThat(old.isActive()).isTrue();
        assertThat(old.getDescription()).isEqualTo("Back again");
        assertThat(old.getModifiedBy()).isEqualTo("system");
    }

    @Test
    void updateRenamesUnlessAnotherCategoryHasTheName() {
        Category cloud = existing(4L, "cloud", true);
        existing(5L, "java", true);

        assertThat(service.update(4L, "cloud", "same name is fine").name()).isEqualTo("cloud");
        assertThat(cloud.getDescription()).isEqualTo("same name is fine");
        assertThatThrownBy(() -> service.update(4L, "java", null)).isInstanceOf(ConflictException.class);
    }

    @Test
    void updatingADeletedOrMissingCategoryIsNotFound() {
        existing(6L, "gone", false);

        assertThatThrownBy(() -> service.update(6L, "x", null)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(7L, "x", null)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRefusesWhileCoursesUseTheCategory() {
        Category used = existing(8L, "used", true);
        when(courseRepository.countByCategory_IdAndActiveTrue(8L)).thenReturn(2L);

        assertThatThrownBy(() -> service.softDelete(8L))
                .isInstanceOfSatisfying(ConflictException.class,
                        error -> assertThat(error.getMessage()).contains("2 course(s)"));
        assertThat(used.isActive()).isTrue();
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void deleteSoftDeletesAnUnusedCategory() {
        Category unused = existing(9L, "unused", true);

        service.softDelete(9L);

        assertThat(unused.isActive()).isFalse();
    }
}
