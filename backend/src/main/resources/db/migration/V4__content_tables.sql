
-- =====================================================
-- V4: CONTENT MODULE TABLES
-- LMS PROJECT - MODULE 3
-- =====================================================


-- =====================================================
-- 1. COURSE_MODULE
-- Stores ordered modules belonging to a course
-- =====================================================

CREATE TABLE course_module (

    id BIGINT NOT NULL AUTO_INCREMENT,

    course_id BIGINT NOT NULL,

    title VARCHAR(150) NOT NULL,

    description TEXT,

    position INT NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    created_by BIGINT,

    PRIMARY KEY (id),

    INDEX idx_module_course (course_id),

    INDEX idx_module_course_position (course_id, position)

) ENGINE=InnoDB;


-- =====================================================
-- 2. LESSON
-- Stores lessons belonging to a course module
-- =====================================================

CREATE TABLE lesson (

    id BIGINT NOT NULL AUTO_INCREMENT,

    module_id BIGINT NOT NULL,

    title VARCHAR(150) NOT NULL,

    description TEXT,

    position INT NOT NULL,

    required BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    created_by BIGINT,

    PRIMARY KEY (id),

    CONSTRAINT fk_lesson_module
        FOREIGN KEY (module_id)
        REFERENCES course_module(id)
        ON DELETE CASCADE,

    INDEX idx_lesson_module (module_id),

    INDEX idx_lesson_module_position (module_id, position)

) ENGINE=InnoDB;


-- =====================================================
-- 3. LEARNING_RESOURCE
-- Stores metadata for lesson resources
-- =====================================================

CREATE TABLE learning_resource (

    id BIGINT NOT NULL AUTO_INCREMENT,

    lesson_id BIGINT NOT NULL,

    title VARCHAR(150) NOT NULL,

    description TEXT,

    resource_type VARCHAR(50) NOT NULL,

    resource_url VARCHAR(1000),

    file_name VARCHAR(255),

    mime_type VARCHAR(100),

    display_order INT NOT NULL DEFAULT 1,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    created_by BIGINT,

    PRIMARY KEY (id),

    CONSTRAINT fk_resource_lesson
        FOREIGN KEY (lesson_id)
        REFERENCES lesson(id)
        ON DELETE CASCADE,

    INDEX idx_resource_lesson (lesson_id),

    INDEX idx_resource_lesson_order (lesson_id, display_order)

) ENGINE=InnoDB;


-- =====================================================
-- 4. LEARNER_PROGRESS
-- Stores individual learner lesson progress
-- =====================================================

CREATE TABLE learner_progress (

    id BIGINT NOT NULL AUTO_INCREMENT,

    learner_id BIGINT NOT NULL,

    lesson_id BIGINT NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',

    progress_percent INT NOT NULL DEFAULT 0,

    started_at TIMESTAMP NULL,

    completed_at TIMESTAMP NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    created_by BIGINT,

    PRIMARY KEY (id),

    CONSTRAINT fk_progress_lesson
        FOREIGN KEY (lesson_id)
        REFERENCES lesson(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_learner_lesson
        UNIQUE (learner_id, lesson_id),

    CONSTRAINT chk_progress_percent
        CHECK (progress_percent BETWEEN 0 AND 100),

    CONSTRAINT chk_progress_status
        CHECK (status IN (
            'NOT_STARTED',
            'IN_PROGRESS',
            'COMPLETED'
        )),

    INDEX idx_progress_learner (learner_id),

    INDEX idx_progress_lesson (lesson_id)

) ENGINE=InnoDB;

