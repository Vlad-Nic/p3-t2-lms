-- A deleted course keeps its row, so other services' references still have a history.
ALTER TABLE courses ADD COLUMN deleted_at DATETIME(6) NULL;
