import { useEffect, useState } from "react";
import { AppShell, toSubnavItems, toDrawerSections, useAppMenu } from "@sh-platform/shell";
import AuthGuard from "./components/AuthGuard";
import { useAuth } from "./hooks/useAuth";
import { companyMenu } from "./menus";
import SearchPage from "./pages/SearchPage";
import MapPage from "./pages/MapPage";
import DetailPage from "./pages/DetailPage";
import NpsAdminPage from "./pages/NpsAdminPage";

const BASE_PATH = "/company";
const DETAIL_RE = /^\/companies\/(\d+)\/?$/;

function currentRoute(): string {
  const p = window.location.pathname;
  if (p === BASE_PATH || p === `${BASE_PATH}/`) return "/";
  return p.startsWith(BASE_PATH) ? p.slice(BASE_PATH.length) || "/" : p;
}

function CompanyLayout() {
  const [path, setPath] = useState(currentRoute);
  const { user, loading, logout } = useAuth();
  const menu = useAppMenu("company", companyMenu);
  const isAdmin = user?.role === "ADMIN";

  useEffect(() => {
    const onPop = () => setPath(currentRoute());
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  const isActive = (href?: string) =>
    href != null && (path === href || (href === "/" && DETAIL_RE.test(path)));
  const detailMatch = DETAIL_RE.exec(path);

  return (
    <AppShell
      currentApp="company"
      subnavItems={toSubnavItems(menu, isAdmin, isActive)}
      drawerSections={toDrawerSections(menu, isAdmin)}
      user={user ? { name: user.name, email: user.email } : null}
      authLoading={loading}
      isAdmin={isAdmin}
      onLogout={logout}
      basePath={BASE_PATH}
      mainClassName="flex-1 overflow-auto"
    >
      {detailMatch ? (
        <DetailPage id={Number(detailMatch[1])} />
      ) : path === "/map" ? (
        <MapPage />
      ) : path === "/admin" || path === "/admin/nps" ? (
        <NpsAdminPage isAdmin={isAdmin} />
      ) : (
        <SearchPage />
      )}
    </AppShell>
  );
}

export default function App() {
  return (
    <AuthGuard>
      <CompanyLayout />
    </AuthGuard>
  );
}
