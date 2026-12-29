-- company-insight schema v9 (idempotent)
-- Ngram FULLTEXT index for fast Korean address substring search (replaces slow LIKE scans).

ALTER TABLE company_addresses ADD FULLTEXT INDEX IF NOT EXISTS ft_company_addresses_text (address_text) WITH PARSER ngram;
