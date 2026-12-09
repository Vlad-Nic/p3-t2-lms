package com.revature.p2.team.lms.course.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// One row of course_prerequisites (V10): "course requires prerequisiteCourse".
// The database blocks duplicates and a course requiring itself.
// Longer loops (A -> B -> A) must be blocked in the service.
@Entity
@Table(name = "course_prerequisites")
public class CoursePrerequisite extends AuditedEntity {

    // The course that has the requirement.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // The course that must be completed first.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prerequisite_course_id", nullable = false)
    private Course prerequisiteCourse;

    protected CoursePrerequisite() {
    }

    public CoursePrerequisite(Course course, Course prerequisiteCourse) {
        this.course = course;
        this.prerequisiteCourse = prerequisiteCourse;
    }

    // No setters: to change a link, deactivate it and add or reactivate another.
    public Course getCourse() {
        return course;
    }

    public Course getPrerequisiteCourse() {
        return prerequisiteCourse;
    }
}