package com.syskan.lms.content.infrastructure;

import com.syskan.lms.content.domain.CourseRef;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CourseRefRepository extends JpaRepository<CourseRef, UUID> {
}