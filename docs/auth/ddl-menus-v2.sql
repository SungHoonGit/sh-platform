-- ============================================================================
-- 앱 메뉴 마스터 v2 (2026-12-17)
-- 대상 DB: sh_pass (auth) — v1 이후 추가분만 (멱등 INSERT IGNORE)
-- 내용: company-insight 메뉴 + platform 내 company 링크/스웨거
-- ============================================================================

-- company (4건)
INSERT IGNORE INTO menus (app, item_id, label, href, icon, is_external, is_primary, section, item_order, roles, visible) VALUES
('company', 'company.search',        '회사 검색',          '/',                          'Search', 0, 1, '검색', 10, NULL,    1),
('company', 'company.map',           '지도',               '/map',                       'Map',    0, 1, '검색', 20, NULL,    1),
('company', 'company.admin.nps',     'NPS 적재',           '/admin/nps',                 NULL,     0, 0, '관리', 30, 'ADMIN', 1),
('company', 'company.tools.swagger', 'Swagger · Company',  '/swagger-ui/index.html',     NULL,     1, 0, '관리', 40, 'ADMIN', 1);

-- platform 추가 (2건)
INSERT IGNORE INTO menus (app, item_id, label, href, icon, is_external, is_primary, section, item_order, roles, visible) VALUES
('platform', 'platform.me.company',            '기업 정보',         '/company/',                          NULL, 0, 0, '개인 서비스', 25,  NULL,    1),
('platform', 'platform.tools.swagger-company', 'Swagger · Company', '/company/swagger-ui/index.html',     NULL, 1, 0, '도구',       155, 'ADMIN', 1);
