-- Migration: Add active status, display ordering, and mandatory backfill to required_documents
ALTER TABLE required_documents ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE required_documents ADD COLUMN IF NOT EXISTS display_order INTEGER NOT NULL DEFAULT 0;

-- Backfill NULL mandatory values to TRUE for backward compatibility
UPDATE required_documents SET mandatory = TRUE WHERE mandatory IS NULL;

-- Backfill display_order sequentially per service_id
WITH ranked AS (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY service_id ORDER BY id) - 1 AS rn
    FROM required_documents
)
UPDATE required_documents r
SET display_order = ranked.rn
FROM ranked
WHERE r.id = ranked.id;
