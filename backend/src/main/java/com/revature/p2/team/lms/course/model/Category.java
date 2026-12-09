package com.revature.p2.team.lms.course.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

// One row of the course_categories table (V10), for example "Java" or "Cloud".
// id, is_active and the audit columns come from AuditedEntity.
@Entity
@Table(name = "course_categories")
public class Category extends AuditedEntity {

    // Unique in the database (uk_course_categories_name).
    @Column(nullable = false, length = 100)
    private String name;

    // Optional, so it can be null.
    @Column(length = 1000)
    private String description;

    // JPA needs an empty constructor; protected stops other code from using it.
    protected Category() {
    }

    public Category(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}