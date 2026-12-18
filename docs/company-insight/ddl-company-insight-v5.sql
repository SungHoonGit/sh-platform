-- company-insight schema v5 (idempotent)
-- Postal code centroid cache for approximate geocoding fallback (source: OpenStreetMap Nominatim).

CREATE TABLE IF NOT EXISTS postal_code_centroids (
    postal_code     VARCHAR(10)  NOT NULL PRIMARY KEY,
    latitude        DECIMAL(10,7) NULL,
    longitude       DECIMAL(10,7) NULL,
    source_code     VARCHAR(50)  NOT NULL DEFAULT 'OSM_NOMINATIM',
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO ingestion_sources (source_code, source_name, source_type) VALUES
('OSM_NOMINATIM', 'OpenStreetMap Nominatim postal code lookup', 'MAP_API');
