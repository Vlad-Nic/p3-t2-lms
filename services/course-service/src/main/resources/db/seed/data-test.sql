-- =====================================================================
-- course-service TEST seed data (P3-ENV-001, ADR 0001)
-- Minimal deterministic dataset, safe to rerun via INSERT IGNORE.
-- =====================================================================

INSERT IGNORE INTO categories (id, name, description, created_by) VALUES
('12000000-0000-4000-8000-000000000001', 'Testing', 'Automated test category', 'seed-test');

INSERT IGNORE INTO courses (id, trainer_id, category_id, title, description, status, level, published_at, created_by) VALUES
('22000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', '12000000-0000-4000-8000-000000000001',
 'Automated Smoke Test Course', 'Published course used by integration smoke tests.',
 'PUBLISHED', 'BEGINNER', '2026-12-01 12:00:00.000000', 'seed-test');
