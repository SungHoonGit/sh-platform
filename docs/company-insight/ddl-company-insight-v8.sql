-- company-insight schema v8 (idempotent)
-- Precomputed legal-region aggregates for fast map cluster queries.

CREATE TABLE IF NOT EXISTS region_stats (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    level          VARCHAR(10)  NOT NULL,
    region_code    VARCHAR(10)  NOT NULL,
    region_name    VARCHAR(100) NULL,
    company_count  BIGINT       NOT NULL DEFAULT 0,
    avg_latitude   DECIMAL(10,7) NULL,
    avg_longitude  DECIMAL(10,7) NULL,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_region_stats_level_code (level, region_code),
    KEY idx_region_stats_level (level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE company_addresses ADD INDEX IF NOT EXISTS idx_company_addresses_legal_geo (legal_code, latitude, longitude, postal_code, company_id);
