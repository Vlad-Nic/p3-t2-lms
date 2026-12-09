package com.revature.p2.team.lms.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.revature.p2.team.lms.common.exceptions.ApiException;
import com.revature.p2.team.lms.common.exceptions.ConflictException;
import com.revature.p2.team.lms.common.exceptions.NotFoundException;
import com.revature.p2.team.lms.common.security.CurrentUser;
import com.revature.p2.team.lms.common.security.RoleName;
import com.revature.p2.team.lms.identity.dto.UserSummary;
import com.revature.p2.team.lms.identity.service.IdentityService;
import com.revature.p2.team.lms.review.dto.CreateReviewRequest;
import com.revature.p2.team.lms.review.dto.ModerationQueueItemResponse;
import com.revature.p2.team.lms.review.dto.RatingSummaryResponse;
import com.revature.p2.team.lms.review.dto.ReviewResponse;
import com.revature.p2.team.lms.review.enums.ReviewModerationStatus;
import com.revature.p2.team.lms.review.integration.CourseVisibility;
import com.revature.p2.team.lms.review.integration.EnrollmentLookup;
import com.revature.p2.team.lms.review.integration.EnrollmentSnapshot;
import com.revature.p2.team.lms.review.model.Review;
import com.revature.p2.team.lms.review.repository.ReviewRepository;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final Long ENROLLMENT_ID = 10L;
    private static final Long COURSE_ID = 20L;
    private static final Long LEARNER_ID = 30L;
    private static final Long ADMIN_ID = 99L;
    private static final Long REVIEW_ID = 5L;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private EnrollmentLookup enrollmentLookup;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private CourseVisibility courseVisibility;

    @Mock
    private IdentityService identityService;

    @InjectMocks
    private ReviewService reviewService;

    private final CreateReviewRequest request = new CreateReviewRequest(4, "Clear and well paced");

    private EnrollmentSnapshot enrollment(boolean completed) {
        return new EnrollmentSnapshot(ENROLLMENT_ID, COURSE_ID, LEARNER_ID, completed);
    }

    private Review review() {
        return new Review(ENROLLMENT_ID, COURSE_ID, LEARNER_ID, 5, "Great course");
    }

    @Test
    void createReviewSavesWaitingReviewForCompletedEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response = reviewService.createReview(ENROLLMENT_ID, request);

        assertThat(response.enrollmentId()).isEqualTo(ENROLLMENT_ID);
        assertThat(response.courseId()).isEqualTo(COURSE_ID);
        assertThat(response.learnerId()).isEqualTo(LEARNER_ID);
        assertThat(response.rating()).isEqualTo(4);
        assertThat(response.content()).isEqualTo("Clear and well paced");
        assertThat(response.moderationStatus()).isEqualTo(ReviewModerationStatus.WAITING);
    }

    @Test
    void createReviewRejectsMissingEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.createReview(ENROLLMENT_ID, request))
                .isInstanceOf(NotFoundException.class);
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReviewRejectsLearnerWhoDoesNotOwnEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID + 1);

        assertThatThrownBy(() -> reviewService.createReview(ENROLLMENT_ID, request))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("REVIEW_NOT_ALLOWED");
                })
                .hasMessageContaining("enrolled learner");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReviewRejectsIncompleteEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(false)));
        when(currentUser.id()).thenReturn(LEARNER_ID);

        assertThatThrownBy(() -> reviewService.createReview(ENROLLMENT_ID, request))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("REVIEW_NOT_ALLOWED");
                })
                .hasMessageContaining("completed");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReviewRejectsSecondReviewForSameEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> reviewService.createReview(ENROLLMENT_ID, request))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo("REVIEW_DUPLICATE"));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void moderateReviewPublishesAndRecordsAdmin() {
        Review review = review();
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(currentUser.id()).thenReturn(ADMIN_ID);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
        when(reviewRepository.save(review)).thenReturn(review);

        ReviewResponse response = reviewService.moderateReview(REVIEW_ID, ReviewModerationStatus.PUBLISHED);

        assertThat(response.moderationStatus()).isEqualTo(ReviewModerationStatus.PUBLISHED);
        assertThat(review.getModeratedBy()).isEqualTo(ADMIN_ID.toString());
        assertThat(review.getModifiedBy()).isEqualTo(ADMIN_ID.toString());
    }

    @Test
    void moderateReviewRejectsNonAdmin() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.moderateReview(REVIEW_ID, ReviewModerationStatus.PUBLISHED))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("ADMIN_ONLY");
                });
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void moderateReviewRejectsWaitingAsTarget() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);

        assertThatThrownBy(() -> reviewService.moderateReview(REVIEW_ID, ReviewModerationStatus.WAITING))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCode()).isEqualTo("INVALID_MODERATION_STATUS");
                });
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void moderateReviewRejectsMissingReview() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.moderateReview(REVIEW_ID, ReviewModerationStatus.HIDDEN))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void moderateReviewRejectsDeactivatedReview() {
        Review review = review();
        review.deactivate("admin");
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

        assertThatThrownBy(() -> reviewService.moderateReview(REVIEW_ID, ReviewModerationStatus.HIDDEN))
                .isInstanceOf(NotFoundException.class);
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void getCourseReviewsReturnsPublishedReviews() {
        Review review = review();
        review.moderate(ReviewModerationStatus.PUBLISHED, ADMIN_ID.toString());
        when(reviewRepository.findAllByCourseIdAndModerationStatusAndActiveTrueOrderByCreatedAtDesc(
                COURSE_ID, ReviewModerationStatus.PUBLISHED)).thenReturn(List.of(review));

        List<ReviewResponse> reviews = reviewService.getCourseReviews(COURSE_ID);

        assertThat(reviews).hasSize(1);
        assertThat(reviews.get(0).moderationStatus()).isEqualTo(ReviewModerationStatus.PUBLISHED);
    }

    @Test
    void getModerationQueueReturnsWaitingReviewsForAdmin() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING))
                .thenReturn(List.of(review()));

        List<ModerationQueueItemResponse> queue = reviewService.getModerationQueue();

        assertThat(queue).extracting(ModerationQueueItemResponse::moderationStatus).containsExactly(ReviewModerationStatus.WAITING);
        assertThat(queue.get(0).courseTitle()).isEmpty();
        assertThat(queue.get(0).learnerName()).isEmpty();
    }

    @Test
    void getModerationQueueRejectsNonAdmin() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.getModerationQueue())
                .isInstanceOf(ApiException.class);
    }

    @Test
    void getCourseRatingReturnsAverageAndCount() {
        when(reviewRepository.averageRating(COURSE_ID, ReviewModerationStatus.PUBLISHED)).thenReturn(4.5);
        when(reviewRepository.countByCourseIdAndModerationStatusAndActiveTrue(COURSE_ID, ReviewModerationStatus.PUBLISHED))
                .thenReturn(2L);

        RatingSummaryResponse summary = reviewService.getCourseRating(COURSE_ID);

        assertThat(summary.courseId()).isEqualTo(COURSE_ID);
        assertThat(summary.averageRating()).isEqualTo(4.5);
        assertThat(summary.reviewCount()).isEqualTo(2);
    }

    @Test
    void getCourseRatingReturnsZeroWhenThereAreNoReviews() {
        when(reviewRepository.averageRating(COURSE_ID, ReviewModerationStatus.PUBLISHED)).thenReturn(null);
        when(reviewRepository.countByCourseIdAndModerationStatusAndActiveTrue(COURSE_ID, ReviewModerationStatus.PUBLISHED))
                .thenReturn(0L);

        RatingSummaryResponse summary = reviewService.getCourseRating(COURSE_ID);

        assertThat(summary.averageRating()).isEqualTo(0.0);
        assertThat(summary.reviewCount()).isZero();
    }

    @Test
    void courseReviewsAreHiddenWhenTheCourseIsNotVisible() {
        doThrow(new NotFoundException("Course 20 was not found")).when(courseVisibility).requireVisible(COURSE_ID);

        assertThatThrownBy(() -> reviewService.getCourseReviews(COURSE_ID))
                .isInstanceOf(NotFoundException.class);
        verify(reviewRepository, never())
                .findAllByCourseIdAndModerationStatusAndActiveTrueOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void courseRatingIsHiddenWhenTheCourseIsNotVisible() {
        doThrow(new NotFoundException("Course 20 was not found")).when(courseVisibility).requireVisible(COURSE_ID);

        assertThatThrownBy(() -> reviewService.getCourseRating(COURSE_ID))
                .isInstanceOf(NotFoundException.class);
        verify(reviewRepository, never()).averageRating(any(), any());
    }

    @Test
    void moderationQueueShowsCourseTitleAndLearnerName() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING))
                .thenReturn(List.of(review(), review()));
        when(courseVisibility.findTitle(COURSE_ID)).thenReturn(Optional.of("Java Basics"));
        when(identityService.findUserById(LEARNER_ID)).thenReturn(Optional.of(
                new UserSummary(LEARNER_ID, "liam@lms.dev", "Liam", "Lopez", Set.of(RoleName.LEARNER), true)));

        List<ModerationQueueItemResponse> queue = reviewService.getModerationQueue();

        assertThat(queue).extracting(ModerationQueueItemResponse::courseTitle).containsExactly("Java Basics", "Java Basics");
        assertThat(queue).extracting(ModerationQueueItemResponse::learnerName).containsExactly("Liam Lopez", "Liam Lopez");
        verify(courseVisibility).findTitle(COURSE_ID);
        verify(identityService).findUserById(LEARNER_ID);
    }

    @Test
    void moderationQueueLeavesBlankLearnerNameEmpty() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING))
                .thenReturn(List.of(review()));
        when(identityService.findUserById(LEARNER_ID)).thenReturn(Optional.of(
                new UserSummary(LEARNER_ID, "liam@lms.dev", null, " ", Set.of(RoleName.LEARNER), true)));

        assertThat(reviewService.getModerationQueue().get(0).learnerName()).isEmpty();
    }

    @Test
    void moderationQueueLooksUpMissingMetadataOnlyOncePerId() {
        when(currentUser.hasRole(RoleName.ADMIN)).thenReturn(true);
        when(reviewRepository.findAllByModerationStatusAndActiveTrueOrderByCreatedAtAsc(ReviewModerationStatus.WAITING))
                .thenReturn(List.of(review(), review(), review()));
        when(courseVisibility.findTitle(COURSE_ID)).thenReturn(Optional.empty());
        when(identityService.findUserById(LEARNER_ID)).thenReturn(Optional.empty());

        List<ModerationQueueItemResponse> queue = reviewService.getModerationQueue();

        assertThat(queue).extracting(ModerationQueueItemResponse::courseTitle).containsOnly("");
        assertThat(queue).extracting(ModerationQueueItemResponse::learnerName).containsOnly("");
        verify(courseVisibility).findTitle(COURSE_ID);
        verify(identityService).findUserById(LEARNER_ID);
    }

    @Test
    void getMyReviewReturnsTheLearnersReview() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(reviewRepository.findByEnrollmentIdAndActiveTrue(ENROLLMENT_ID)).thenReturn(Optional.of(review()));

        ReviewResponse response = reviewService.getMyReview(ENROLLMENT_ID);

        assertThat(response.enrollmentId()).isEqualTo(ENROLLMENT_ID);
        assertThat(response.moderationStatus()).isEqualTo(ReviewModerationStatus.WAITING);
    }

    @Test
    void getMyReviewIsNotFoundWhenTheLearnerHasNotReviewed() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID);
        when(reviewRepository.findByEnrollmentIdAndActiveTrue(ENROLLMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.getMyReview(ENROLLMENT_ID))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getMyReviewRejectsMissingEnrollment() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.getMyReview(ENROLLMENT_ID))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getMyReviewRejectsAnotherLearner() {
        when(enrollmentLookup.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment(true)));
        when(currentUser.id()).thenReturn(LEARNER_ID + 1);

        assertThatThrownBy(() -> reviewService.getMyReview(ENROLLMENT_ID))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(reviewRepository, never()).findByEnrollmentIdAndActiveTrue(any());
    }
}
