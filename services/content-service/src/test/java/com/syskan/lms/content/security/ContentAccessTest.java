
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.syskan.lms.content.common.exception.ApiException;
import com.syskan.lms.content.common.exception.ResourceNotFoundException;
import com.syskan.lms.content.domain.CourseModule;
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
        return authentication(UUID.randomUUID().toString(), "token-value", roles);
    }

    private JwtAuthenticationToken authWithUserId(String... roles) {
        return authentication(userId.toString(), "token-value", roles);
    }

    private JwtAuthenticationToken authWithTokenAndUserId(String... roles) {
        return authentication(userId.toString(), "token-value", roles);
    }

    private JwtAuthenticationToken authentication(
            String subject,
            String tokenValue,
            String... roles) {

        Instant now = Instant.now();

        Jwt jwt = Jwt.withTokenValue(tokenValue)
                .header("alg", "none")
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();

        List<SimpleGrantedAuthority> authorities = java.util.Arrays.stream(roles)
                .map(SimpleGrantedAuthority::new)
                .toList();

        return new JwtAuthenticationToken(jwt, authorities);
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
        JwtAuthenticationToken auth = authentication(
                "not-a-uuid", "token-value"
        );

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
        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        assertEquals(courseId, contentAccess.requireExistingLesson(lessonId));

        verify(lessonRepository).findCourseIdByLessonId(lessonId);
    }

    @Test
    void requireExistingLesson_shouldThrowWhenNotFound() {
        when(lessonRepository.findCourseIdByLessonId(lessonId))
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
        assertDoesNotThrow(() ->
                contentAccess.requireCourseManager(
                        courseId, authWithRoles("ROLE_ADMIN")
                ));

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldReturnWhenAdminAlsoHasTrainerRole() {
        assertDoesNotThrow(() ->
                contentAccess.requireCourseManager(
                        courseId, authWithRoles("ROLE_TRAINER", "ROLE_ADMIN")
                ));

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldThrowWhenNotTrainerOrAdmin() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseManager(
                        courseId, authWithRoles("ROLE_LEARNER")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("TRAINER_OR_ADMIN_REQUIRED", ex.getCode());

        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseManager_shouldThrowWhenCourseLookupNull() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value")).thenReturn(null);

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

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, null));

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

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(
                        courseId, UUID.randomUUID()
                ));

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

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, userId));

        assertDoesNotThrow(() ->
                contentAccess.requireCourseManager(courseId, auth)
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

        assertDoesNotThrow(() ->
                contentAccess.requireModuleManager(
                        moduleId, authWithRoles("ROLE_ADMIN")
                )
        );

        verify(courseModuleRepository).findById(moduleId);
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireModuleManager_shouldPropagateModuleNotFound() {
        when(courseModuleRepository.findById(moduleId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireModuleManager(
                        moduleId, authWithRoles("ROLE_ADMIN")
                )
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
                .thenReturn(new CourseClient.CourseReference(
                        courseId, UUID.randomUUID()
                ));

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
        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        assertDoesNotThrow(() ->
                contentAccess.requireLessonManager(
                        lessonId, authWithRoles("ROLE_ADMIN")
                )
        );

        verify(lessonRepository).findCourseIdByLessonId(lessonId);
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireLessonManager_shouldPropagateLessonNotFound() {
        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireLessonManager(
                        lessonId, authWithRoles("ROLE_ADMIN")
                )
        );
    }

    @Test
    void requireLessonManager_shouldEnforceCourseOwnership() {
        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(
                        courseId, UUID.randomUUID()
                ));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLessonManager(lessonId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    // --------------------------------------------------
    // requireLearnerSelf
    // --------------------------------------------------

    @Test
    void requireLearnerSelf_shouldReturnWhenSelf() {
        assertDoesNotThrow(() ->
                contentAccess.requireLearnerSelf(
                        userId, authWithUserId("ROLE_LEARNER")
                )
        );
    }

    @Test
    void requireLearnerSelf_shouldThrowWhenOtherLearner() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerSelf(
                        UUID.randomUUID(), authWithUserId("ROLE_LEARNER")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());
    }

    @Test
    void requireLearnerSelf_shouldThrowWhenAdminTargetsAnotherUser() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerSelf(
                        UUID.randomUUID(), authWithUserId("ROLE_ADMIN")
                )
        );

        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());
    }

    @Test
    void requireLearnerSelf_shouldThrowWhenTrainerTargetsAnotherUser() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerSelf(
                        UUID.randomUUID(), authWithUserId("ROLE_TRAINER")
                )
        );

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

        assertDoesNotThrow(() ->
                contentAccess.requireEnrollment(courseId, auth)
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
        assertDoesNotThrow(() ->
                contentAccess.requireCourseViewAccess(
                        UUID.randomUUID(), courseId,
                        authWithRoles("ROLE_ADMIN")
                )
        );

        verifyNoInteractions(courseClient, enrollmentClient);
    }

    @Test
    void requireCourseViewAccess_shouldReturnWhenTrainerOwnsCourse() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, userId));

        assertDoesNotThrow(() ->
                contentAccess.requireCourseViewAccess(userId, courseId, auth)
        );

        verify(courseClient).get(courseId, "token-value");
        verifyNoInteractions(enrollmentClient);
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerNotOwner() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(
                        courseId, UUID.randomUUID()
                ));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(userId, courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerLookupFails() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value")).thenReturn(null);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(userId, courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenTrainerReferenceHasNullTrainerId() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, null));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(userId, courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldReturnWhenLearnerIsEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                contentAccess.requireCourseViewAccess(userId, courseId, auth)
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
                () -> contentAccess.requireCourseViewAccess(userId, courseId, auth)
        );

        assertEquals("ENROLLMENT_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenLearnerRequestsAnotherLearnersProgress() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        UUID.randomUUID(), courseId, auth
                )
        );

        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());

        verifyNoInteractions(enrollmentClient, courseClient);
    }

    @Test
    void requireCourseViewAccess_shouldThrowWhenNoRecognizedRole() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseViewAccess(
                        userId, courseId, authWithRoles("ROLE_GUEST")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("FORBIDDEN", ex.getCode());

        verifyNoInteractions(courseClient, enrollmentClient);
    }

    // --------------------------------------------------
    // requireCourseContentAccess
    // --------------------------------------------------

    @Test
    void requireCourseContentAccess_shouldReturnWhenAdmin() {
        assertDoesNotThrow(() ->
                contentAccess.requireCourseContentAccess(
                        courseId, authWithRoles("ROLE_ADMIN")
                )
        );

        verifyNoInteractions(courseClient, enrollmentClient);
    }

    @Test
    void requireCourseContentAccess_shouldReturnWhenTrainerOwnsCourse() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, userId));

        assertDoesNotThrow(() ->
                contentAccess.requireCourseContentAccess(courseId, auth)
        );

        verify(courseClient).get(courseId, "token-value");
        verifyNoInteractions(enrollmentClient);
    }

    @Test
    void requireCourseContentAccess_shouldThrowWhenTrainerNotOwner() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(
                        courseId, UUID.randomUUID()
                ));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseContentAccess(courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseContentAccess_shouldThrowWhenTrainerLookupFails() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value")).thenReturn(null);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseContentAccess(courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseContentAccess_shouldThrowWhenTrainerReferenceHasNullTrainerId() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_TRAINER");

        when(courseClient.get(courseId, "token-value"))
                .thenReturn(new CourseClient.CourseReference(courseId, null));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseContentAccess(courseId, auth)
        );

        assertEquals("COURSE_OWNERSHIP_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseContentAccess_shouldReturnWhenLearnerIsEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                contentAccess.requireCourseContentAccess(courseId, auth)
        );

        verify(enrollmentClient).isEnrolled(courseId, "token-value");
        verifyNoInteractions(courseClient);
    }

    @Test
    void requireCourseContentAccess_shouldThrowWhenLearnerNotEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(false);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseContentAccess(courseId, auth)
        );

        assertEquals("ENROLLMENT_REQUIRED", ex.getCode());
    }

    @Test
    void requireCourseContentAccess_shouldThrowWhenNoRecognizedRole() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireCourseContentAccess(
                        courseId, authWithRoles("ROLE_GUEST")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("FORBIDDEN", ex.getCode());

        verifyNoInteractions(courseClient, enrollmentClient);
    }

    // --------------------------------------------------
    // requireLearnerProgressUpdateAccess
    // --------------------------------------------------

    @Test
    void requireLearnerProgressUpdateAccess_shouldReturnWhenLearnerSelfAndEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                contentAccess.requireLearnerProgressUpdateAccess(
                        userId, lessonId, auth
                )
        );

        verify(lessonRepository).findCourseIdByLessonId(lessonId);
        verify(enrollmentClient).isEnrolled(courseId, "token-value");
    }

    @Test
    void requireLearnerProgressUpdateAccess_shouldThrowWhenNotLearner() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_TRAINER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerProgressUpdateAccess(
                        userId, lessonId, auth
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("LEARNER_REQUIRED", ex.getCode());

        verifyNoInteractions(lessonRepository, enrollmentClient);
    }

    @Test
    void requireLearnerProgressUpdateAccess_shouldThrowWhenAdminNotLearner() {
        JwtAuthenticationToken auth = authWithRoles("ROLE_ADMIN");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerProgressUpdateAccess(
                        userId, lessonId, auth
                )
        );

        assertEquals("LEARNER_REQUIRED", ex.getCode());

        verifyNoInteractions(lessonRepository, enrollmentClient);
    }

    @Test
    void requireLearnerProgressUpdateAccess_shouldThrowWhenLearnerTargetsAnotherUser() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerProgressUpdateAccess(
                        UUID.randomUUID(), lessonId, auth
                )
        );

        assertEquals("LEARNER_SELF_REQUIRED", ex.getCode());

        verifyNoInteractions(lessonRepository, enrollmentClient);
    }

    @Test
    void requireLearnerProgressUpdateAccess_shouldThrowWhenLessonNotFound() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> contentAccess.requireLearnerProgressUpdateAccess(
                        userId, lessonId, auth
                )
        );

        verifyNoInteractions(enrollmentClient);
    }

    @Test
    void requireLearnerProgressUpdateAccess_shouldThrowWhenNotEnrolled() {
        JwtAuthenticationToken auth =
                authWithTokenAndUserId("ROLE_LEARNER");

        when(lessonRepository.findCourseIdByLessonId(lessonId))
                .thenReturn(Optional.of(courseId));

        when(enrollmentClient.isEnrolled(courseId, "token-value"))
                .thenReturn(false);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> contentAccess.requireLearnerProgressUpdateAccess(
                        userId, lessonId, auth
                )
        );

        assertEquals("ENROLLMENT_REQUIRED", ex.getCode());
    }
}


