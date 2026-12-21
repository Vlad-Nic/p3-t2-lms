package com.syskan.lms.review.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syskan.lms.review.domain.EligibilityProjection;
import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.support.MySqlTestBase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class EligibilityProjectionRepositoryTest extends MySqlTestBase {

    @Autowired
    private EligibilityProjectionRepository eligibility;

    @Autowired
    private ReviewRepository reviews;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM eligibility_projection");
    }

    @Test
    void savedProjectionIsFoundByEnrollmentWithDatabaseColumnsFilled() {
        Instant completedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        EligibilityProjection saved = eligibility.saveAndFlush(
                new EligibilityProjection(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), completedAt));

        EligibilityProjection found = eligibility.findByEnrollmentId(saved.getEnrollmentId()).orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getLearnerId()).isEqualTo(saved.getLearnerId());
        assertThat(found.getCourseId()).isEqualTo(saved.getCourseId());
        assertThat(found.getCompletedAt()).isEqualTo(completedAt);
        assertThat(found.getCreatedAt()).isEqualTo(saved.getCreatedAt());
        assertThat(found.getUpdatedAt()).isNotNull();
        assertThat(found.getCreatedBy()).isEqualTo("system");
        assertThat(found.getVersion()).isZero();
    }

    @Test
    void existsByEnrollmentId() {
        EligibilityProjection saved = eligibility.saveAndFlush(newProjection());

        assertThat(eligibility.existsByEnrollmentId(saved.getEnrollmentId())).isTrue();
        assertThat(eligibility.existsByEnrollmentId(UUID.randomUUID())).isFalse();
        assertThat(eligibility.findByEnrollmentId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void sameEnrollmentCannotBeStoredTwice() {
        EligibilityProjection first = eligibility.saveAndFlush(newProjection());
        EligibilityProjection duplicate = new EligibilityProjection(
                first.getEnrollmentId(), first.getLearnerId(), first.getCourseId(), Instant.now());

        assertThatThrownBy(() -> eligibility.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void projectionMakesAReviewPossibleForThatEnrollment() {
        EligibilityProjection projection = eligibility.saveAndFlush(newProjection());

        Review review = reviews.saveAndFlush(new Review(
                projection.getEnrollmentId(), projection.getCourseId(), projection.getLearnerId(), 5, "Loved it"));

        assertThat(reviews.findByEnrollmentId(projection.getEnrollmentId())).map(Review::getId).contains(review.getId());
    }

    private EligibilityProjection newProjection() {
        return new EligibilityProjection(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), Instant.now());
    }
}
