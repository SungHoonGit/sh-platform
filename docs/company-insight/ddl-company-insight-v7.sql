-- company-insight schema v7 (idempotent)
-- Legal district code columns: addresses get mapped codes; NPS rows capture 고객법정동주소코드 on import.

ALTER TABLE company_addresses ADD COLUMN IF NOT EXISTS legal_code VARCHAR(10) NULL;
ALTER TABLE company_addresses ADD COLUMN IF NOT EXISTS legal_source VARCHAR(30) NULL;
ALTER TABLE company_addresses ADD COLUMN IF NOT EXISTS legal_matched_at DATETIME NULL;
ALTER TABLE company_addresses ADD INDEX IF NOT EXISTS idx_company_addresses_legal_code (legal_code);

ALTER TABLE nps_workplace_monthly ADD COLUMN IF NOT EXISTS legal_code VARCHAR(10) NULL;
