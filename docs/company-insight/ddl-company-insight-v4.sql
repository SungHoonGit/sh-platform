-- company-insight schema v4 (idempotent)
-- Employment / industrial accident insurance workplace status (source: KCOMWEL 15059256).

CREATE TABLE IF NOT EXISTS employment_insurance_status (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id              BIGINT       NOT NULL,
    biz_no                  CHAR(10)     NULL,
    insurance_type          CHAR(1)      NOT NULL COMMENT '1: industrial accident, 2: employment',
    workplace_name          VARCHAR(100) NULL,
    permanent_count         INT          NULL COMMENT 'permanent staff count',
    address_text            VARCHAR(200) NULL,
    postal_code             VARCHAR(10)  NULL,
    established_date        CHAR(8)      NULL,
    employment_industry_cd  VARCHAR(10)  NULL,
    employment_industry_nm  VARCHAR(100) NULL,
    accident_industry_cd    VARCHAR(10)  NULL,
    accident_industry_nm    VARCHAR(100) NULL,
    join_type               CHAR(1)      NULL COMMENT 'saeopFg',
    collected_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_employment_insurance_company_type (company_id, insurance_type),
    KEY idx_employment_insurance_biz_no (biz_no),
    CONSTRAINT fk_employment_insurance_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
