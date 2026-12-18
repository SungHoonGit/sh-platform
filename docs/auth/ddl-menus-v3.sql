-- ============================================================================
-- 앱 메뉴 마스터 v3 (2026-12-18)
-- 대상 DB: sh_pass (auth)
-- 내용: company 관리자 메뉴를 NPS 적재(/admin/nps)에서 관리자 대시보드(/admin)로 변경 (멱등)
-- ============================================================================

UPDATE menus
SET label = '관리자 대시보드', href = '/admin'
WHERE app = 'company' AND item_id IN ('company.admin', 'company.admin.nps');

INSERT IGNORE INTO menus (app, item_id, label, href, icon, is_external, is_primary, section, item_order, roles, visible) VALUES
('company', 'company.admin', '관리자 대시보드', '/admin', NULL, 0, 0, '관리', 30, 'ADMIN', 1);

DELETE FROM menus WHERE app = 'company' AND item_id = 'company.admin.nps';
