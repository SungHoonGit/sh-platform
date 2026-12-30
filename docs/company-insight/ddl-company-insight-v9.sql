-- company-insight schema v9 (idempotent)
-- Business registry canonical tables (P4): businesses / establishments / establishment_sources.

CREATE TABLE IF NOT EXISTS businesses (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    biz_no              VARCHAR(10) NULL,
    display_name        VARCHAR(255) NOT NULL,
    representative_name VARCHAR(100) NULL,
    corp_reg_no         VARCHAR(13) NULL,
    dart_corp_code      VARCHAR(8)  NULL,
    founded_date        DATE NULL,
    business_status     VARCHAR(20) NULL,
    tax_type            VARCHAR(100) NULL,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_businesses_biz_no (biz_no),
    KEY idx_businesses_name (display_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS establishments (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id           BIGINT NULL,
    biz_no                VARCHAR(10) NULL,
    name                  VARCHAR(255) NOT NULL,
    branch_name           VARCHAR(100) NULL,
    address_text          VARCHAR(500) NULL,
    postal_code           VARCHAR(10) NULL,
    legal_code            VARCHAR(10) NULL,
    latitude              DECIMAL(10,7) NULL,
    longitude             DECIMAL(10,7) NULL,
    geocode_status        VARCHAR(20) NULL,
    industry_source_code  VARCHAR(20) NULL,
    industry_source_system VARCHAR(20) NULL,
    internal_industry_code VARCHAR(10) NULL,
    sbiz_scls_code        VARCHAR(6)  NULL,
    employee_count        INT NULL,
    source_system         VARCHAR(20) NOT NULL,
    source_key            VARCHAR(64) NOT NULL,
    created_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_establishments_source_key (source_system, source_key),
    KEY idx_establishments_biz_no (biz_no),
    KEY idx_establishments_business (business_id),
    KEY idx_establishments_legal_geo (legal_code, latitude, longitude),
    KEY idx_establishments_name (name),
    KEY idx_establishments_industry (internal_industry_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS establishment_sources (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    establishment_id    BIGINT NOT NULL,
    source_system       VARCHAR(20) NOT NULL,
    source_key          VARCHAR(64) NOT NULL,
    collected_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_establishment_sources_key (source_system, source_key),
    KEY idx_establishment_sources_est (establishment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
