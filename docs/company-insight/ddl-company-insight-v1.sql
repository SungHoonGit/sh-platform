-- company-insight schema v1 (idempotent)
-- Core master tables. Source-specific snapshot tables are added in later DDLs.

CREATE TABLE IF NOT EXISTS ingestion_sources (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_code     VARCHAR(50)  NOT NULL COMMENT 'NPS_CSV,NTS_BIZ_STATUS,FSC_FINANCE,SBIZ_STORE,OPENDART,NAVER_GEOCODING',
    source_name     VARCHAR(100) NOT NULL,
    source_type     VARCHAR(30)  NOT NULL COMMENT 'FILE,OPEN_API,MAP_API',
    enabled         TINYINT(1)   NOT NULL DEFAULT 1,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_ingestion_sources_code (source_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS companies (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_key         VARCHAR(64)  NOT NULL COMMENT 'internal stable key',
    display_name        VARCHAR(255) NOT NULL,
    biz_no              CHAR(10)     NULL COMMENT 'business registration number (10 digits)',
    corp_reg_no         CHAR(13)     NULL COMMENT 'corporate registration number',
    dart_corp_code      CHAR(8)      NULL COMMENT 'OpenDART corp_code',
    representative_name VARCHAR(100) NULL,
    company_status      VARCHAR(30)  NULL COMMENT 'ACTIVE/CLOSED/UNKNOWN etc',
    founded_date        DATE         NULL,
    employee_count      INT          NULL,
    industry_name       VARCHAR(200) NULL,
    source_updated_at   DATETIME     NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_companies_company_key (company_key),
    KEY idx_companies_biz_no (biz_no),
    KEY idx_companies_corp_reg_no (corp_reg_no),
    KEY idx_companies_dart_corp_code (dart_corp_code),
    KEY idx_companies_display_name (display_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS company_names (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT       NOT NULL,
    name_type       VARCHAR(30)  NOT NULL COMMENT 'LEGAL,TRADE,BRAND,ALIAS',
    name_value      VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    source_code     VARCHAR(50)  NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_company_names_company_type_norm (company_id, name_type, normalized_name),
    KEY idx_company_names_normalized (normalized_name),
    CONSTRAINT fk_company_names_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS company_addresses (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT        NOT NULL,
    address_type    VARCHAR(30)   NOT NULL COMMENT 'ROAD,JIBUN,WORKPLACE',
    address_text    VARCHAR(500)  NOT NULL,
    sido            VARCHAR(50)   NULL,
    sigungu         VARCHAR(50)   NULL,
    road_name       VARCHAR(200)  NULL,
    postal_code     VARCHAR(10)   NULL,
    latitude        DECIMAL(10,7) NULL,
    longitude       DECIMAL(10,7) NULL,
    geocode_status  VARCHAR(20)   NULL COMMENT 'PENDING,MATCHED,FAILED,MANUAL',
    geocode_source  VARCHAR(50)   NULL,
    is_primary      TINYINT(1)    NOT NULL DEFAULT 0,
    source_code     VARCHAR(50)   NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_company_addresses_company (company_id),
    KEY idx_company_addresses_lat_lng (latitude, longitude),
    KEY idx_company_addresses_sigungu (sigungu),
    CONSTRAINT fk_company_addresses_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ingestion_runs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_code     VARCHAR(50)  NOT NULL,
    run_type        VARCHAR(30)  NOT NULL COMMENT 'FILE_IMPORT,API_SYNC,GEOCODE,HISTORY_SYNC',
    status          VARCHAR(20)  NOT NULL COMMENT 'RUNNING,SUCCESS,FAILED,PARTIAL',
    started_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at        DATETIME     NULL,
    total_count     INT          NULL,
    success_count   INT          NULL,
    fail_count      INT          NULL,
    message         VARCHAR(1000) NULL,
    KEY idx_ingestion_runs_source_started (source_code, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS source_snapshots (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT       NULL,
    source_code     VARCHAR(50)  NOT NULL,
    snapshot_key    VARCHAR(120) NULL COMMENT 'natural key from source (biz_no+yyyymm etc)',
    payload_json    JSON         NULL,
    collected_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_source_snapshots_company_source (company_id, source_code),
    KEY idx_source_snapshots_key (source_code, snapshot_key),
    CONSTRAINT fk_source_snapshots_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO ingestion_sources (source_code, source_name, source_type) VALUES
('NPS_CSV', 'National Pension monthly workplace CSV', 'FILE'),
('NTS_BIZ_STATUS', 'NTS business status OpenAPI', 'OPEN_API'),
('FSC_FINANCE', 'FSC corporate financial statements OpenAPI', 'OPEN_API'),
('SBIZ_STORE', 'Small business store info OpenAPI', 'OPEN_API'),
('OPENDART', 'OpenDART disclosure API', 'OPEN_API'),
('FSC_CORP_BASIC', 'FSC corporate basic outline OpenAPI', 'OPEN_API'),
('KCOMWEL', 'KCOMWEL employment/industrial accident insurance OpenAPI', 'OPEN_API'),
('NPS_OPENAPI', 'National Pension OpenAPI', 'OPEN_API'),
('NAVER_GEOCODING', 'Naver Geocoding API', 'MAP_API');
