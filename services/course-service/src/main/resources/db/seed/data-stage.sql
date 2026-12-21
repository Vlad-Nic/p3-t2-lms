-- =====================================================================
-- course-service STAGE seed data (P3-ENV-001, ADR 0001)
-- Realistic published catalogue for staging, safe to rerun via INSERT IGNORE.
-- =====================================================================

INSERT IGNORE INTO categories (id, name, description, created_by) VALUES
('13000000-0000-4000-8000-000000000001', 'Backend Engineering', 'Java, APIs, and microservice architecture', 'seed-stage'),
('13000000-0000-4000-8000-000000000002', 'Cloud Operations', 'Containers, observability, and deployment pipelines', 'seed-stage');

INSERT IGNORE INTO courses (id, trainer_id, category_id, title, description, status, level, published_at, created_by) VALUES
('23000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', '13000000-0000-4000-8000-000000000001',
 'Production Spring Boot APIs', 'Designing resilient, secure REST APIs with Spring Boot and MySQL.',
 'PUBLISHED', 'INTERMEDIATE', '2026-12-01 12:00:00.000000', 'seed-stage'),

('23000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000002', '13000000-0000-4000-8000-000000000002',
 'Containerized LMS Deployment', 'Staging and operating containerized services with health probes.',
 'PUBLISHED', 'ADVANCED', '2026-12-02 12:00:00.000000', 'seed-stage');
