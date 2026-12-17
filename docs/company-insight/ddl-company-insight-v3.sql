-- company-insight schema v3 (idempotent)
-- SBIZ store POI layer (source: Small Business Development Institute store API).
-- NTS/FSC responses are stored in source_snapshots (v1).

CREATE TABLE IF NOT EXISTS sbiz_stores (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    bizes_id        VARCHAR(30)  NOT NULL COMMENT 'SBIZ store id',
    bizes_nm        VARCHAR(200) NOT NULL COMMENT 'store name',
    brch_nm         VARCHAR(100) NULL,
    inds_lcls_cd    VARCHAR(10)  NULL,
    inds_lcls_nm    VARCHAR(50)  NULL,
    inds_mcls_cd    VARCHAR(10)  NULL,
    inds_mcls_nm    VARCHAR(50)  NULL,
    inds_scls_cd    VARCHAR(10)  NULL,
    inds_scls_nm    VARCHAR(100) NULL,
    ksic_cd         VARCHAR(10)  NULL,
    ksic_nm         VARCHAR(100) NULL,
    ctprvn_cd       VARCHAR(5)   NULL,
    ctprvn_nm       VARCHAR(30)  NULL,
    signgu_cd       VARCHAR(10)  NULL,
    signgu_nm       VARCHAR(30)  NULL,
    adong_cd        VARCHAR(15)  NULL,
    adong_nm        VARCHAR(30)  NULL,
    lno_adr         VARCHAR(500) NULL,
    rdnm_adr        VARCHAR(500) NULL,
    new_zipcd       VARCHAR(10)  NULL,
    lat             DECIMAL(12,8) NULL,
    lon             DECIMAL(12,8) NULL,
    stdr_ym         CHAR(6)      NULL,
    collected_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sbiz_stores_bizes_id (bizes_id),
    KEY idx_sbiz_stores_lat_lng (lat, lon),
    KEY idx_sbiz_stores_name (bizes_nm)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
