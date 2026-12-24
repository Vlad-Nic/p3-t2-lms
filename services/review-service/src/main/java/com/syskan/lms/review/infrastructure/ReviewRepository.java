package com.syskan.lms.review.infrastructure;

import com.syskan.lms.review.domain.Review;
import com.syskan.lms.review.domain.ReviewModerationStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    boolean existsByEnrollmentId(UUID enrollmentId);

    Optional<Review> findByEnrollmentId(UUID enrollmentId);

    Page<Review> findAllByCourseIdAndModerationStatus(UUID courseId, ReviewModerationStatus status, Pageable pageable);

    Page<Review> findAllByModerationStatus(ReviewModerationStatus status, Pageable pageable);

    long countByCourseIdAndModerationStatus(UUID courseId, ReviewModerationStatus status);

    @Query("select avg(r.rating) from Review r where r.courseId = :courseId and r.moderationStatus = :status")
    Double averageRating(@Param("courseId") UUID courseId, @Param("status") ReviewModerationStatus status);
}
