-- company-insight schema v2 (idempotent)
-- NPS workplace monthly facts (source of truth: monthly CSV file).

CREATE TABLE IF NOT EXISTS nps_workplace_monthly (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id           BIGINT       NULL,
    biz_no               CHAR(10)     NULL,
    workplace_name       VARCHAR(255) NOT NULL,
    workplace_name_norm  VARCHAR(255) NOT NULL,
    address_text         VARCHAR(500) NULL,
    postal_code          VARCHAR(10)  NULL,
    employee_count       INT          NULL,
    subscriber_count     INT          NULL,
    monthly_charge       BIGINT       NULL,
    new_join_count       INT          NULL,
    lost_join_count      INT          NULL,
    reference_yyyymm     CHAR(6)      NOT NULL,
    source_file_name     VARCHAR(255) NULL,
    collected_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_nps_monthly_company (company_id),
    KEY idx_nps_monthly_biz_no (biz_no),
    KEY idx_nps_monthly_ref (reference_yyyymm),
    UNIQUE KEY uk_nps_monthly_biz_ref_name (biz_no, reference_yyyymm, workplace_name_norm),
    CONSTRAINT fk_nps_monthly_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
