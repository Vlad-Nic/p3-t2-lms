-- =====================================================================
-- course-service DEV seed data (P3-ENV-001, ADR 0001)
-- Safe to rerun: fixed UUIDs + INSERT IGNORE.
-- Trainer IDs match identity-service dev seed users in infra/README.md:
--   trainer1@lms.local = 20000000-0000-4000-8000-000000000001
--   trainer2@lms.local = 20000000-0000-4000-8000-000000000002
-- =====================================================================

INSERT IGNORE INTO categories (id, name, description, created_by) VALUES
('11000000-0000-4000-8000-000000000001', 'Java', 'Java and Spring Boot backend development', 'seed-dev'),
('11000000-0000-4000-8000-000000000002', 'Cloud', 'Containers, Kubernetes, and cloud architecture', 'seed-dev'),
('11000000-0000-4000-8000-000000000003', 'Data', 'Relational databases, SQL, and event streaming', 'seed-dev');

INSERT IGNORE INTO courses (id, trainer_id, category_id, title, description, status, level, published_at, created_by) VALUES
('21000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', '11000000-0000-4000-8000-000000000001',
 'Spring Boot Microservices', 'Build independent REST services with Spring Boot, Flyway, and MySQL.',
 'PUBLISHED', 'INTERMEDIATE', '2026-12-01 12:00:00.000000', 'seed-dev'),

('21000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000001', '11000000-0000-4000-8000-000000000001',
 'Java 25 Fundamentals', 'Core language features, records, pattern matching, and testing.',
 'PUBLISHED', 'BEGINNER', '2026-12-02 12:00:00.000000', 'seed-dev'),

('21000000-0000-4000-8000-000000000003', '20000000-0000-4000-8000-000000000002', '11000000-0000-4000-8000-000000000002',
 'Docker Compose for Teams', 'Run multi-service local stacks with health checks and private networks.',
 'PUBLISHED', 'BEGINNER', '2026-12-03 12:00:00.000000', 'seed-dev'),

('21000000-0000-4000-8000-000000000004', '20000000-0000-4000-8000-000000000002', '11000000-0000-4000-8000-000000000003',
 'Kafka Sagas and Outbox Patterns', 'Draft course covering transactional outbox and idempotent consumers.',
 'DRAFT', 'ADVANCED', NULL, 'seed-dev'),

('21000000-0000-4000-8000-000000000005', '20000000-0000-4000-8000-000000000001', '11000000-0000-4000-8000-000000000003',
 'Legacy Monolith SQL Migration', 'Archived overview of migrating a shared schema to database-per-service.',
 'ARCHIVED', 'INTERMEDIATE', '2026-11-15 12:00:00.000000', 'seed-dev');
