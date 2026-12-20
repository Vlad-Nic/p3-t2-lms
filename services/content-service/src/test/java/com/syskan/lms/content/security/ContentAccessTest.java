package com.syskan.lms.content.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.syskan.lms.content.common.exception.ApiException;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;
import com.syskan.lms.content.domain.CourseModule;
import com.syskan.lms.content.domain.Lesson;
import com.syskan.lms.content.infrastructure.CourseClient;
import com.syskan.lms.content.infrastructure.CourseModuleRepository;
import com.syskan.lms.content.infrastructure.EnrollmentClient;
import com.syskan.lms.content.infrastructure.LessonRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class ContentAccessTest {

    @Mock
    private CourseClient courseClient;

    @Mock
    private EnrollmentClient enrollmentClient;

    @Mock
    private CourseModuleRepository courseModuleRepository;

    @Mock
    private LessonRepository lessonRepository;

    private ContentAccess contentAccess;

    private UUID userId;
    private UUID courseId;
    private UUID moduleId;
    private UUID lessonId;

    @BeforeEach
    void setUp() {
        contentAccess = new ContentAccess(
                courseClient,
                enrollmentClient,
                courseModuleRepository,
                lessonRepository
        );

        userId = UUID.randomUUID();
        courseId = UUID.randomUUID();
        moduleId = UUID.randomUUID();
        lessonId = UUID.randomUUID();
    }

    // --------------------------------------------------
    // Authentication helpers
    // --------------------------------------------------

    private JwtAuthenticationToken authWithRoles(String... roles) {
        Jwt jwt = mock(Jwt.class);

        return new JwtAuthenticationToken(jwt, authorities(roles));
    }

    private JwtAuthenticationToken authWithUserId(String... roles) {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn(userId.toString());

        return new JwtAuthenticationToken(jwt, authorities(roles));
    }

    private JwtAuthenticationToken authWithTokenAndUserId(String... roles) {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn(userId.toString());
        when(jwt.getTokenValue()).thenReturn("token-value");

        return new JwtAuthenticationToken(jwt, authorities(roles));
    }

    private List<SimpleGrantedAuthority> authorities(String... roles) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();

        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }

        return authorities;
    }

    // --------------------------------------------------
    // userId
    // --------------------------------------------------

    @Test
    void userId_shouldParseSubjectAsUuid() {
        JwtAuthenticationToken auth = authWithUserId("ROLE_LEARNER");

        assertEquals(userId, contentAccess.userId(auth));
    }

    @Test
    void userId_shouldThrowWhenSubjectIsNotUuid() {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("not-a-uuid");

        JwtAuthenticationToken auth =
                new JwtAuthenticationToken(jwt, List.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> contentAccess.userId(auth)
        );
    }

    // --------------------------------------------------
    // isAdmin / isTrainer / isLearner
    // --------------------------------------------------

    @Test
    void isAdmin_shouldReturnTrueWhenAdminRolePresent() {
        assertTrue(contentAccess.isAdmin(authWithRoles("ROLE_ADMIN")));
    }

    @Test
    void isAdmin_shouldReturnFalseWhenAdminRoleAbsent() {
        assertFalse(contentAccess.isAdmin(authWithRoles("ROLE_LEARNER")));
    }

    @Test
    void isAdmin_shouldReturnFalseWhenNoAuthoritiesPresent() {
        assertFalse(contentAccess.isAdmin(authWithRoles()));
    }

    @Test
    void isTrainer_shouldReturnTrueWhenTrainerRolePresent() {
        assertTrue(contentAccess.isTrainer(authWithRoles("ROLE_TRAINER")));
    }

    @Test
    void isTrainer_shouldReturnFalseWhenTrainerRoleAbsent() {
        assertFalse(contentAccess.isTrainer(authWithRoles("ROLE_LEARNER")));
    }

    @Test
    void isTrainer_shouldReturnFalseWhenNoAuthoritiesPresent() {
        assertFalse(contentAccess.isTrainer(authWithRoles()));
    }

    @Test
    void isLearner_shouldReturnTrueWhenLearnerRolePresent() {
        assertTrue(contentAccess.isLearner(authWithRoles("ROLE_LEARNER")));
    }

    @Test
    void isLearner_shouldReturnFalseWhenLearnerRoleAbsent() {
        assertFalse(contentAccess.isLearner(authWithRoles("ROLE_ADMIN")));
    }

    @Test
    void isLearner_shouldReturnFalseWhenNoAuthoritiesPresent() {
        assertFalse(contentAccess.isLearner(authWithRoles()));
    }

    // --------------------------------------------------
    // requireExistingModule
    // --------------------------------------------------

    @Test
    void requireExistingModule_shouldReturnCourseId() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.of(module));

        assertEquals(courseId, contentAccess.requireExistingModule(moduleId));

        verify(courseModuleRepository).findById(moduleId);
    }

    @Test
    void requireExistingModule_shouldThrowWhenNotFound() {
        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireExistingModule(moduleId)
        );

        assertTrue(ex.getMessage().contains(moduleId.toString()));
    }

    // --------------------------------------------------
    // requireExistingLesson
    // --------------------------------------------------

    @Test
    void requireExistingLesson_shouldReturnCourseId() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        Lesson lesson = mock(Lesson.class);
        when(lesson.getModule()).thenReturn(module);

        when(lessonRepository.findById(lessonId))
                .thenReturn(Optional.of(lesson));

        assertEquals(courseId, contentAccess.requireExistingLesson(lessonId));

        verify(lessonRepository).findById(lessonId);
    }

    @Test
    void requireExistingLesson_shouldThrowWhenNotFound() {
        when(lessonRepository.findById(lessonId))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireExistingLesson(lessonId)
        );

        assertTrue(ex.getMessage().contains(lessonId.toString()));
    }

    // --------------------------------------------------
    // requireCourseManager
    // --------------------------------------------------

    @Test
    void requireCourseManager_shouldReturnWhenAdmin() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldReturnWhenAdminAlsoHasTrainerRole() {
        JwtAuthenticationToken auth =
                authWithRoles("ROLE_TRAINER", "ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldThrowWhenNotTrainerOrAdmin() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_LEARNER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("TRAINER_OR_ADMIN_REQUIRED", ex.getCode());

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldThrowWhenCourseLookupNull() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(null);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        assertEquals("COURSE_LOOKUP_FAILED", ex.getCode());
    }

    @Test
    void requireCourseManager_shouldThrowWhenCourseTrainerIdNull() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        CourseClient.CourseReference ref =
                new CourseClient.CourseReference(courseId, null);

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(ref);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        assertEquals("COURSE_LOOKUP_FAILED", ex.getCode());
    }

    @Test
    void requireCourseManager_shouldThrowWhenTrainerNotOwner() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        CourseClient.CourseReference ref =
                new CourseClient.CourseReference(
                        courseId,
                        UUID.randomUUID()
                );

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(ref);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseManager_shouldReturnWhenTrainerOwnsCourse() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        CourseClient.CourseReference ref =
                new CourseClient.CourseReference(courseId, userId);

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(ref);

        assertDoesNotThrow(
                () -> contentAccess.requireCourseManager(courseId, auth)
        );

        verify(courseClient).get(courseId, "token-value");
    }

    // --------------------------------------------------
    // requireModuleManager
    // --------------------------------------------------

    @Test
    void requireModuleManager_shouldDelegateToCourseManager() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.of(module));

        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireModuleManager(moduleId, auth)
        );

        verify(courseModuleRepository).findById(moduleId);
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireModuleManager_shouldPropagateModuleNotFound() {
        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.empty());

        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireModuleManager(moduleId, auth)
        );
    }

    @Test
    void requireModuleManager_shouldEnforceCourseOwnership() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.of(module));

        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(
                        new CourseClient.CourseReference(
                                courseId,
                                UUID.randomUUID()
                        )
                );

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireModuleManager(moduleId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    // --------------------------------------------------
    // requireLessonManager
    // --------------------------------------------------

    @Test
    void requireLessonManager_shouldDelegateToCourseManager() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        Lesson lesson = mock(Lesson.class);
        when(lesson.getModule()).thenReturn(module);

        when(lessonRepository.findById(lessonId))
                .thenReturn(Optional.of(lesson));

        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireLessonManager(lessonId, auth)
        );

        verify(lessonRepository).findById(lessonId);
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireLessonManager_shouldPropagateLessonNotFound() {
        when(lessonRepository.findById(lessonId))
                .thenReturn(Optional.empty());

        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireLessonManager(lessonId, auth)
        );
    }

    @Test
    void requireLessonManager_shouldEnforceCourseOwnership() {
        CourseModule module = mock(CourseModule.class);
        when(module.getCourseId()).thenReturn(courseId);

        Lesson lesson = mock(Lesson.class);
        when(lesson.getModule()).thenReturn(module);

        when(lessonRepository.findById(lessonId))
                .thenReturn(Optional.of(lesson));

        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(
                        new CourseClient.CourseReference(
                                courseId,
                                UUID.randomUUID()
                        )
                );

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLessonManager(lessonId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    // --------------------------------------------------
    // requireLearnerSelfOrAdmin
    // --------------------------------------------------

    @Test
    void requireLearnerSelfOrAdmin_shouldReturnWhenAdmin() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireLearnerSelfOrAdmin(
                        UUID.randomUUID(),
                        auth
                )
        );
    }

    @Test
    void requireLearnerSelfOrAdmin_shouldReturnWhenSelf() {
        JwtAuthenticationToken auth = authWithUserId("ROLE_LEARNER");

        assertDoesNotThrow(
                () -> contentAccess.requireLearnerSelfOrAdmin(userId, auth)
        );
    }

    @Test
    void requireLearnerSelfOrAdmin_shouldThrowWhenOtherLearner() {
        JwtAuthenticationToken auth = authWithUserId("ROLE_LEARNER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerSelfOrAdmin(
                        UUID.randomUUID(),
                        auth
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());
    }

    @Test
    void requireLearnerSelfOrAdmin_shouldThrowWhenTrainerTargetsAnotherUser() {
        JwtAuthenticationToken auth = authWithUserId("ROLE_TRAINER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerSelfOrAdmin(
                        UUID.randomUUID(),
                        auth
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());
    }

    // --------------------------------------------------
    // requireEnrollment
    // --------------------------------------------------

    @Test
    void requireEnrollment_shouldReturnWhenEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(true);

        assertDoesNotThrow(
                () -> contentAccess.requireEnrollment(courseId, auth)
        );

        verify(enrollmentClient).isEnrolled(courseId, "token-value");
    }

    @Test
    void requireEnrollment_shouldThrowWhenNotEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(false);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireEnrollment(courseId, auth)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("ENROLLMENT_REQUIRED", ex.getCode());
    }

    // --------------------------------------------------
    // requireCourseViewAccess
    // --------------------------------------------------

    @Test
    void requireCourseViewAccess_shouldReturnWhenAdmin() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        assertDoesNotThrow(
                () -> contentAccess.requireCourseViewAccess(
                        UUID.randomUUID(),
                        courseId,
                        auth
                )
        );

        verifyNoInteractions(courseClient, enrollmentClient);
    }

    @Test
    void requireCourseViewAccess_shouldReturnWhenTrainerOwnsCourse() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(
                        new CourseClient.CourseReference(courseId, userId)
                );

        assertDoesNotThrow(
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        verify(courseClient).get(courseId, "token-value");
        verifyNoInteractions(enrollmentClient);
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerNotOwner() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(
                        new CourseClient.CourseReference(
                                courseId,
                                UUID.randomUUID()
                        )
                );

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerLookupFails() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(null);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerReferenceHasNullTrainerId() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(
                        new CourseClient.CourseReference(courseId, null)
                );

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldReturnWhenLearnerIsEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(true);

        assertDoesNotThrow(
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        verify(enrollmentClient).isEnrolled(courseId, "token-value");
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenLearnerNotEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(false);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        assertEquals("ENROLLMENT_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenNoRecognizedRole() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_GUEST");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId,
                        courseId,
                        auth
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("FORBIDDEN", ex.getCode());
        verifyNoInteractions(courseClient, enrollmentClient);
    }
}

