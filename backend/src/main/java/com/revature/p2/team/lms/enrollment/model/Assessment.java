package com.revature.p2.team.lms.enrollment.model;

import com.revature.p2.team.lms.common.model.AuditableEntity;
import com.revature.p2.team.lms.enrollment.enums.AssessmentStatus;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "assessment")
public class Assessment extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private AssessmentStatus status = AssessmentStatus.DRAFT;

    @Column(name = "passing_percentage", nullable = false)
    private int passingPercentage = 70;

    protected Assessment() {
    }

    public Assessment(Long courseId, String title) {
        this.courseId = courseId;
        this.title = title;
    }

    public Long getId() {
        return id;
    }

    public Long getCourseId() {
        return courseId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public AssessmentStatus getStatus() {
        return status;
    }

    public void setStatus(AssessmentStatus status) {
        this.status = status;
    }

    public int getPassingPercentage() {
        return passingPercentage;
    }

    public void setPassingPercentage(int passingPercentage) {

        if (passingPercentage < 0 || passingPercentage > 100) {
            throw new IllegalArgumentException(
                    "Passing percentage must be between 0 and 100.");
        }

        this.passingPercentage = passingPercentage;
    }
}