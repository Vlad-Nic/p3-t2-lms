package com.revature.p2.team.lms.course.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// One row of course_objectives (V10): a single learning objective of a course.
// Each objective is its own row, so the list is never stored in one column.
@Entity
@Table(name = "course_objectives")
public class CourseObjective extends AuditedEntity {

    // Every objective belongs to exactly one course.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Display order starting at 1 (the database rejects 0 or less).
    @Column(nullable = false)
    private Integer position;

    // Named objective_text in SQL so it doesn't clash with the TEXT type name.
    @Column(name = "objective_text", nullable = false, length = 1000)
    private String text;

    protected CourseObjective() {
    }

    public CourseObjective(Course course, Integer position, String text) {
        this.course = course;
        this.position = position;
        this.text = text;
    }

    public Course getCourse() {
        return course;
    }

    public Integer getPosition() {
        return position;
    }

    // The service keeps active positions 1..N with no gaps when reordering.
    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}