-- company-insight schema v6 (idempotent)
-- Legal district (법정동) code master from 행정안전부_행정표준코드_법정동코드 (15077871, StanReginCd).

CREATE TABLE IF NOT EXISTS legal_districts (
    region_cd       VARCHAR(10)  NOT NULL PRIMARY KEY,
    sido_cd         VARCHAR(10)  NULL,
    sgg_cd          VARCHAR(10)  NULL,
    umd_cd          VARCHAR(10)  NULL,
    ri_cd           VARCHAR(10)  NULL,
    locatadd_nm     VARCHAR(200) NULL,
    locallow_nm     VARCHAR(100) NULL,
    locathigh_cd    VARCHAR(10)  NULL,
    locat_order     INT          NULL,
    locat_rm        VARCHAR(500) NULL,
    adpt_de         VARCHAR(8)   NULL,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_legal_districts_path (locathigh_cd),
    INDEX idx_legal_districts_name (locatadd_nm(50))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO ingestion_sources (source_code, source_name, source_type) VALUES
('LEGAL_DISTRICT', '행안부 행정표준코드 법정동코드', 'API_SYNC');
