import { useEffect, useState } from "react";
import { AppShell, toSubnavItems, toDrawerSections, useAppMenu } from "@sh-platform/shell";
import AuthGuard from "./components/AuthGuard";
import { SyncProgressProvider, useSyncNotifications } from "./contexts/SyncProgressContext";
import { useAuth, type AuthState } from "./hooks/useAuth";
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

function CompanyLayout({ user, loading, logout, isAdmin }: Pick<AuthState, "user" | "loading" | "logout"> & { isAdmin: boolean }) {
  const [path, setPath] = useState(currentRoute);
  const menu = useAppMenu("company", companyMenu);
  const notifications = useSyncNotifications();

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
      notifications={isAdmin ? notifications : undefined}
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

function CompanyLayoutWithProgress() {
  const { user, loading, logout } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  return (
    <SyncProgressProvider enabled={isAdmin}>
      <CompanyLayout user={user} loading={loading} logout={logout} isAdmin={isAdmin} />
    </SyncProgressProvider>
  );
}

export default function App() {
  return (
    <AuthGuard>
      <CompanyLayoutWithProgress />
    </AuthGuard>
  );
}
