import { useEffect, useState } from "react";

type Company = { id: number; displayName: string; bizNo?: string; companyStatus?: string; industryName?: string };

export default function App() {
  const [q, setQ] = useState("");
  const [items, setItems] = useState<Company[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const keyword = q.trim();
    if (!keyword) {
      setItems([]);
      setError("");
      return;
    }
    const handle = setTimeout(async () => {
      setLoading(true);
      setError("");
      try {
        const res = await fetch(`/company/api/v1/companies?q=${encodeURIComponent(keyword)}&limit=20`, {
          credentials: "include",
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const body = await res.json();
        setItems(Array.isArray(body?.data) ? body.data : []);
      } catch {
        setError("검색에 실패했습니다. 로그인 상태를 확인해 주세요.");
        setItems([]);
      } finally {
        setLoading(false);
      }
    }, 250);
    return () => clearTimeout(handle);
  }, [q]);

  return (
    <main className="min-h-screen bg-slate-50 text-slate-900">
      <div className="mx-auto max-w-4xl px-6 py-12">
        <p className="text-sm font-medium text-slate-500">SH Platform</p>
        <h1 className="mt-2 text-3xl font-bold">Company Insight</h1>
        <p className="mt-3 text-slate-600">회사명으로 회사를 검색합니다. (데이터 적재 전에는 결과가 비어 있을 수 있습니다)</p>

        <div className="mt-8">
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="회사명 검색"
            className="w-full rounded-lg border border-slate-300 bg-white px-4 py-3 text-sm outline-none focus:border-slate-500"
          />
        </div>

        <div className="mt-4 text-sm text-slate-500">
          {loading ? "검색 중..." : q.trim() ? `${items.length}건` : ""}
        </div>
        {error ? <div className="mt-3 text-sm text-red-600">{error}</div> : null}

        <ul className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {items.map((c) => (
            <li key={c.id} className="px-4 py-3">
              <div className="font-medium">{c.displayName}</div>
              <div className="mt-1 text-xs text-slate-500">
                {[c.bizNo, c.industryName, c.companyStatus].filter(Boolean).join(" · ") || "정보 없음"}
              </div>
            </li>
          ))}
          {!loading && q.trim() && items.length === 0 && !error ? (
            <li className="px-4 py-6 text-sm text-slate-500">검색 결과가 없습니다.</li>
          ) : null}
        </ul>
      </div>
    </main>
  );
}
