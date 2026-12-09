-- Development seed placeholder: add at least 10 valid rows per agreed table.
-- Scope team-owned records by team_id; use synthetic data only.
-- SQL auto-initialization is disabled. Coordinate loading with M1.
-- =====================================================================
-- Development seed data (synthetic only). Load AFTER Flyway has created the tables.
-- Each module appends its own section below, in module order (M1 first,
-- because other modules reference users.id).
-- INSERT IGNORE makes the file safe to run more than once.
-- =====================================================================

-- ---------------------------------------------------------------------
-- M1 Identity, Users & Roles (owner: Kervin Benoit)
-- All dev users share the password:  Password123!   (BCrypt hash below)
-- ids 1-2 = admins, 3-6 = trainers, 7-14 = learners, 15 = inactive learner
-- ---------------------------------------------------------------------
INSERT IGNORE INTO users (id, email, password_hash, first_name, last_name, phone, is_active) VALUES
    (1,  'admin1@lms.dev',    '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Alice',   'Admin',    '555-0101', TRUE),
    (2,  'admin2@lms.dev',    '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Aaron',   'Adams',    '555-0102', TRUE),
    (3,  'trainer1@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Tina',    'Turner',   '555-0201', TRUE),
    (4,  'trainer2@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Tom',     'Thompson', '555-0202', TRUE),
    (5,  'trainer3@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Teresa',  'Torres',   '555-0203', TRUE),
    (6,  'trainer4@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Tyler',   'Tate',     '555-0204', TRUE),
    (7,  'learner1@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Liam',    'Lopez',    '555-0301', TRUE),
    (8,  'learner2@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Lara',    'Lewis',    '555-0302', TRUE),
    (9,  'learner3@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Leo',     'Long',     '555-0303', TRUE),
    (10, 'learner4@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Lucy',    'Lane',     '555-0304', TRUE),
    (11, 'learner5@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Logan',   'Lee',      '555-0305', TRUE),
    (12, 'learner6@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Lily',    'Larsen',   '555-0306', TRUE),
    (13, 'learner7@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Lucas',   'Lambert',  '555-0307', TRUE),
    (14, 'learner8@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Layla',   'Lynch',    '555-0308', TRUE),
    (15, 'inactive@lms.dev',  '$2a$10$Y6HInv.7wi8v1S0J0IDs2OeoccsQ5Dtdv3vim7hw7t9KxdmdGJLNi', 'Ivan',    'Inactive', '555-0399', FALSE);

INSERT IGNORE INTO user_roles (user_id, role_id)
    SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ADMIN'
    WHERE u.email IN ('admin1@lms.dev', 'admin2@lms.dev');

INSERT IGNORE INTO user_roles (user_id, role_id)
    SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'TRAINER'
    WHERE u.email IN ('trainer1@lms.dev', 'trainer2@lms.dev', 'trainer3@lms.dev', 'trainer4@lms.dev');

INSERT IGNORE INTO user_roles (user_id, role_id)
    SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'LEARNER'
    WHERE u.email LIKE 'learner%@lms.dev' OR u.email = 'inactive@lms.dev';

-- One admin is also a trainer, to test users with more than one role.
INSERT IGNORE INTO user_roles (user_id, role_id)
    SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'TRAINER'
    WHERE u.email = 'admin1@lms.dev';

-- ---------------------------------------------------------------------
-- M2 Course & Curriculum: add your seed rows below this line
-- ----------------------------------------------------------------------- Demo courses for the catalogue. No schema change was needed, so this lives
-- here instead of a V11 migration. Trainers are the M1 users 3-6 above.
-- Fixed ids keep INSERT IGNORE safe to re-run and keep the links below valid.

-- 10 categories (one is soft-deleted, to demo that it is hidden).
INSERT IGNORE INTO course_categories (id, name, description, is_active) VALUES
    (1,  'Java',           'Core Java and the JVM',                 TRUE),
    (2,  'Spring',         'Spring Boot and Spring Data',           TRUE),
    (3,  'Databases',      'SQL, MySQL and data modelling',         TRUE),
    (4,  'Frontend',       'React, JavaScript and CSS',             TRUE),
    (5,  'Cloud',          'AWS and cloud deployment',              TRUE),
    (6,  'DevOps',         'Git, CI/CD and containers',             TRUE),
    (7,  'Testing',        'JUnit, Mockito and Jest',               TRUE),
    (8,  'Security',       'Authentication and secure coding',      TRUE),
    (9,  'Soft Skills',    'Communication and teamwork',            TRUE),
    (10, 'Legacy Tools',   'Retired category kept for history',     FALSE);

-- 10 courses: 6 PUBLISHED (show in the catalogue), 2 DRAFT, 1 ARCHIVED,
-- 1 soft-deleted. Published courses have a category, trainer and objectives,
-- the same rules CourseService.publish enforces.
INSERT IGNORE INTO courses (id, title, description, category_id, trainer_id, status, is_active) VALUES
    (1,  'Java Fundamentals',        'Variables, control flow, classes and collections.',   1, 3, 'PUBLISHED', TRUE),
    (2,  'Object-Oriented Java',     'Inheritance, interfaces and design principles.',      1, 3, 'PUBLISHED', TRUE),
    (3,  'SQL and MySQL Basics',     'Tables, joins, indexes and transactions.',            3, 4, 'PUBLISHED', TRUE),
    (4,  'Spring Boot REST APIs',    'Controllers, services, JPA and validation.',          2, 4, 'PUBLISHED', TRUE),
    (5,  'React Essentials',         'Components, state, hooks and routing.',               4, 5, 'PUBLISHED', TRUE),
    (6,  'Testing with JUnit',       'Unit tests, Mockito and test-driven development.',    7, 6, 'PUBLISHED', TRUE),
    (7,  'AWS for Developers',       'Deploying Spring Boot apps to AWS.',                  5, 5, 'DRAFT',     TRUE),
    (8,  'Secure Web Applications',  'JWT, roles and common web vulnerabilities.',          NULL, NULL, 'DRAFT', TRUE),
    (9,  'Java 8 Streams (Retired)', 'Replaced by Java Fundamentals.',                      1, 3, 'ARCHIVED',  TRUE),
    (10, 'Deleted Demo Course',      'Soft-deleted row; must not appear anywhere.',         6, 6, 'PUBLISHED', FALSE);

-- Objectives: positions 1..N per course with no gaps.
INSERT IGNORE INTO course_objectives (id, course_id, position, objective_text) VALUES
    (1,  1, 1, 'Write and run a Java program'),
    (2,  1, 2, 'Use loops, conditions and methods'),
    (3,  1, 3, 'Store data in Lists and Maps'),
    (4,  2, 1, 'Model a problem with classes and interfaces'),
    (5,  2, 2, 'Apply encapsulation and polymorphism'),
    (6,  3, 1, 'Design normalised tables'),
    (7,  3, 2, 'Write joins and aggregate queries'),
    (8,  4, 1, 'Build a REST controller'),
    (9,  4, 2, 'Persist entities with Spring Data JPA'),
    (10, 5, 1, 'Build components with props and state'),
    (11, 5, 2, 'Fetch data from an API'),
    (12, 6, 1, 'Write unit tests with JUnit 5'),
    (13, 6, 2, 'Mock dependencies with Mockito'),
    (14, 7, 1, 'Deploy an application to AWS'),
    (15, 9, 1, 'Use the Java 8 Stream API');

-- Prerequisites ("course_id requires prerequisite_course_id"). No loops.
-- Row 10 is a removed link (is_active FALSE) to demo soft delete.
INSERT IGNORE INTO course_prerequisites (id, course_id, prerequisite_course_id, is_active) VALUES
    (1,  2, 1, TRUE),
    (2,  4, 2, TRUE),
    (3,  4, 3, TRUE),
    (4,  6, 1, TRUE),
    (5,  7, 4, TRUE),
    (6,  8, 4, TRUE),
    (7,  8, 5, TRUE),
    (8,  5, 1, TRUE),
    (9,  6, 2, TRUE),
    (10, 3, 1, FALSE);
