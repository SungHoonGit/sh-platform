import { Search, Map as MapIcon } from "lucide-react";
import type { AppMenu } from "@sh-platform/shell";

/** company-insight 앱 메뉴 소스 (DB화 대비 — GET /menus 스키마와 동일) */
export const companyMenu: AppMenu = {
  app: "company",
  items: [
    { id: "company.search", label: "회사 검색", href: "/", icon: Search, primary: true, section: "검색", order: 10 },
    { id: "company.map", label: "지도", href: "/map", icon: MapIcon, primary: true, section: "검색", order: 20 },
    { id: "company.admin.nps", label: "NPS 적재", href: "/admin/nps", section: "관리", roles: ["ADMIN"], order: 30 },
    { id: "company.tools.swagger", label: "Swagger · Company", href: "/swagger-ui/index.html", external: true, section: "관리", roles: ["ADMIN"], order: 40 },
  ],
};
