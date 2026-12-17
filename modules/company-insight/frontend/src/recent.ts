export type RecentCompany = { id: number; displayName: string; bizNo?: string; viewedAt: number };

const KEY = "company-insight:recent";
const MAX = 10;

export function loadRecent(): RecentCompany[] {
  try {
    const raw = localStorage.getItem(KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? (parsed as RecentCompany[]).filter((r) => r && typeof r.id === "number") : [];
  } catch {
    // ignore storage/parse errors
    return [];
  }
}

export function pushRecent(item: Omit<RecentCompany, "viewedAt">) {
  try {
    const next = [{ ...item, viewedAt: Date.now() }, ...loadRecent().filter((r) => r.id !== item.id)].slice(0, MAX);
    localStorage.setItem(KEY, JSON.stringify(next));
  } catch {
    // ignore quota/private-mode errors
  }
}

export function clearRecent() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    // ignore storage errors
  }
}
