import { useEffect, useState } from "react";
import { apiGet } from "../api/client";
import { clearRecent, loadRecent, type RecentCompany } from "../recent";

type Company = { id: number; displayName: string; bizNo?: string; companyStatus?: string; industryName?: string };
type SearchType = "ALL" | "NAME" | "BIZ_NO" | "ADDRESS" | "INDUSTRY";

const SEARCH_TYPES: { value: SearchType; label: string }[] = [
  { value: "ALL", label: "전체" },
  { value: "NAME", label: "회사명" },
  { value: "BIZ_NO", label: "사업자번호" },
  { value: "ADDRESS", label: "주소" },
  { value: "INDUSTRY", label: "업종" },
];

function formatBizNo(bizNo?: string): string {
  if (!bizNo) return "";
  const d = bizNo.replace(/[^0-9]/g, "");
  return d.length === 10 ? `${d.slice(0, 3)}-${d.slice(3, 5)}-${d.slice(5)}` : bizNo;
}

export default function SearchPage() {
  const [q, setQ] = useState("");
  const [type, setType] = useState<SearchType>("ALL");
  const [items, setItems] = useState<Company[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [recent, setRecent] = useState<RecentCompany[]>([]);

  useEffect(() => {
    setRecent(loadRecent());
  }, []);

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
        const data = await apiGet<Company[]>(
          `/companies?q=${encodeURIComponent(keyword)}&type=${type}&limit=20`,
        );
        setItems(Array.isArray(data) ? data : []);
      } catch {
        setError("검색에 실패했습니다. 로그인 상태를 확인해 주세요.");
        setItems([]);
      } finally {
        setLoading(false);
      }
    }, 250);
    return () => clearTimeout(handle);
  }, [q, type]);

  const onClearRecent = () => {
    clearRecent();
    setRecent([]);
  };

  return (
    <div className="mx-auto max-w-4xl px-6 py-8">
      <h1 className="text-2xl font-bold text-slate-900">회사 검색</h1>
      <p className="mt-2 text-sm text-slate-600">
        회사명·사업자등록번호·주소로 회사를 검색합니다. (적재된 데이터가 없으면 결과가 비어 있을 수 있습니다)
      </p>

      <div className="mt-6">
        <input
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder="회사명 · 사업자등록번호 · 주소 · 업종 검색"
          className="w-full rounded-lg border border-slate-300 bg-white px-4 py-3 text-sm outline-none focus:border-slate-500"
        />
      </div>

      <div className="mt-3 flex flex-wrap gap-2">
        {SEARCH_TYPES.map((option) => (
          <button
            key={option.value}
            type="button"
            onClick={() => setType(option.value)}
            className={`rounded-full border px-3 py-1 text-xs ${
              type === option.value
                ? "border-slate-900 bg-slate-900 text-white"
                : "border-slate-300 bg-white text-slate-600 hover:border-slate-500"
            }`}
          >
            {option.label}
          </button>
        ))}
      </div>

      <div className="mt-3 flex items-center justify-between text-sm text-slate-500">
        <span>{loading ? "검색 중..." : q.trim() ? `${items.length}건` : ""}</span>
        {q.trim() ? (
          <a
            href={`/company/map?q=${encodeURIComponent(q.trim())}&type=${type}`}
            className="text-xs font-medium text-slate-700 underline-offset-2 hover:underline"
          >
            지도에서 보기
          </a>
        ) : null}
      </div>
      {error ? <div className="mt-3 text-sm text-red-600">{error}</div> : null}

      {q.trim() ? (
        <ul className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {items.map((c) => (
            <li key={c.id}>
              <a href={`/company/companies/${c.id}`} className="block px-4 py-3 hover:bg-slate-50">
                <div className="font-medium text-slate-900">{c.displayName}</div>
                <div className="mt-1 text-xs text-slate-500">
                  {[formatBizNo(c.bizNo), c.industryName, c.companyStatus].filter(Boolean).join(" · ") || "정보 없음"}
                </div>
              </a>
            </li>
          ))}
          {!loading && items.length === 0 && !error ? (
            <li className="px-4 py-6 text-sm text-slate-500">검색 결과가 없습니다.</li>
          ) : null}
        </ul>
      ) : (
        <div className="mt-4">
          <div className="flex items-baseline justify-between">
            <h2 className="text-sm font-semibold text-slate-700">최근 본 사업자</h2>
            {recent.length > 0 ? (
              <button type="button" onClick={onClearRecent} className="text-xs text-slate-400 hover:text-slate-700">
                전체 삭제
              </button>
            ) : null}
          </div>
          {recent.length === 0 ? (
            <p className="mt-2 text-sm text-slate-400">최근 본 사업자가 없습니다. (이 브라우저에만 저장됩니다)</p>
          ) : (
            <ul className="mt-2 divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
              {recent.map((r) => (
                <li key={r.id}>
                  <a href={`/company/companies/${r.id}`} className="block px-4 py-3 hover:bg-slate-50">
                    <div className="font-medium text-slate-900">{r.displayName}</div>
                    <div className="mt-1 text-xs text-slate-500">{formatBizNo(r.bizNo) || "정보 없음"}</div>
                  </a>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
