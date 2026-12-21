-- Keep the original validation decision timestamp. Existing completed rows
-- have no reliable historical completion timestamp, so leave it NULL.
ALTER TABLE enrollments ADD COLUMN completed_at DATETIME(6) NULL;
