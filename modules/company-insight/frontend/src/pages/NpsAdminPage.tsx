import { useState, type FormEvent } from "react";
import { apiPost } from "../api/client";

type ImportResult = { total: number; inserted: number; skipped: number; failed: number };
type GeocodeResult = { processed: number; matched: number; failed: number; remaining: number };

function SyncSection({
  title,
  description,
  endpoint,
  defaultLimit,
  keys,
}: {
  title: string;
  description: string;
  endpoint: string;
  defaultLimit: number;
  keys: [string, string][];
}) {
  const [limit, setLimit] = useState(String(defaultLimit));
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<Record<string, number> | null>(null);
  const [error, setError] = useState("");

  const run = async () => {
    setBusy(true);
    setError("");
    setResult(null);
    try {
      const n = Number(limit) || defaultLimit;
      const res = await apiPost<Record<string, number>>(`${endpoint}?limit=${n}`, {});
      setResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="mt-8">
      <h2 className="text-lg font-bold text-slate-900">{title}</h2>
      <p className="mt-2 text-sm text-slate-600">{description}</p>
      <div className="mt-4 flex items-end gap-3 rounded-lg border border-slate-200 bg-white p-5">
        <label className="block w-40">
          <span className="text-sm font-medium text-slate-700">최대 건수</span>
          <input
            value={limit}
            onChange={(e) => setLimit(e.target.value)}
            type="number"
            min={1}
            max={200}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
          />
        </label>
        <button
          type="button"
          onClick={run}
          disabled={busy}
          className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
        >
          {busy ? "동기화 중..." : "동기화 실행"}
        </button>
      </div>
      {error ? <div className="mt-3 text-sm text-red-600">{error}</div> : null}
      {result ? (
        <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-700">
          {keys.map(([key, label]) => `${label} ${result[key] ?? 0}건`).join(" · ")}
        </div>
      ) : null}
    </section>
  );
}

export default function NpsAdminPage({ isAdmin }: { isAdmin: boolean }) {
  const [filePath, setFilePath] = useState("");
  const [referenceYyyymm, setReferenceYyyymm] = useState("");
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<ImportResult | null>(null);
  const [error, setError] = useState("");
  const [geocodeLimit, setGeocodeLimit] = useState("50");
  const [geocoding, setGeocoding] = useState(false);
  const [geocodeResult, setGeocodeResult] = useState<GeocodeResult | null>(null);
  const [geocodeError, setGeocodeError] = useState("");
  const [apiMaxRows, setApiMaxRows] = useState("1000");
  const [apiSyncing, setApiSyncing] = useState(false);
  const [apiResult, setApiResult] = useState<ImportResult | null>(null);
  const [apiError, setApiError] = useState("");
  const [historyMonths, setHistoryMonths] = useState("12");
  const [historyLimit, setHistoryLimit] = useState("100");
  const [historyBusy, setHistoryBusy] = useState(false);
  const [historyResult, setHistoryResult] = useState<ImportResult | null>(null);
  const [historyError, setHistoryError] = useState("");

  if (!isAdmin) {
    return <div className="mx-auto max-w-3xl px-6 py-8 text-sm text-slate-600">관리자만 접근할 수 있습니다.</div>;
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError("");
    setResult(null);
    try {
      const params = new URLSearchParams({
        filePath: filePath.trim(),
        referenceYyyymm: referenceYyyymm.trim(),
      });
      const res = await apiPost<ImportResult>(`/admin/nps/imports?${params.toString()}`, {});
      setResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  };

  const syncApi = async () => {
    setApiSyncing(true);
    setApiError("");
    setApiResult(null);
    try {
      const maxRows = Number(apiMaxRows) || 1000;
      const res = await apiPost<ImportResult>(`/admin/nps/api-sync?maxRows=${maxRows}`, {});
      setApiResult(res);
    } catch (err) {
      setApiError(err instanceof Error ? err.message : String(err));
    } finally {
      setApiSyncing(false);
    }
  };

  const syncHistory = async () => {
    setHistoryBusy(true);
    setHistoryError("");
    setHistoryResult(null);
    try {
      const months = Number(historyMonths) || 12;
      const limit = Number(historyLimit) || 100;
      const res = await apiPost<ImportResult>(`/admin/nps/history-sync?months=${months}&limit=${limit}`, {});
      setHistoryResult(res);
    } catch (err) {
      setHistoryError(err instanceof Error ? err.message : String(err));
    } finally {
      setHistoryBusy(false);
    }
  };

  const runGeocode = async () => {
    setGeocoding(true);
    setGeocodeError("");
    setGeocodeResult(null);
    try {
      const limit = Number(geocodeLimit) || 50;
      const res = await apiPost<GeocodeResult>(`/admin/addresses/geocode?limit=${limit}`, {});
      setGeocodeResult(res);
    } catch (err) {
      setGeocodeError(err instanceof Error ? err.message : String(err));
    } finally {
      setGeocoding(false);
    }
  };

  return (
    <div className="mx-auto max-w-3xl px-6 py-8">
      <h1 className="text-2xl font-bold text-slate-900">NPS 적재</h1>
      <p className="mt-2 text-sm text-slate-600">
        국민연금 사업장 데이터를 적재합니다. (관리자 전용, 멱등 적재)
      </p>

      <section className="mt-6">
        <h2 className="text-lg font-bold text-slate-900">OpenAPI 동기화</h2>
        <p className="mt-2 text-sm text-slate-600">
          공공데이터포털 OpenAPI(odcloud, 최신 월별 스냅샷 자동 선택)에서 사업장 내역을 조회해 적재합니다. 1회 최대 10,000건.
        </p>
        <div className="mt-4 flex items-end gap-3 rounded-lg border border-slate-200 bg-white p-5">
          <label className="block w-40">
            <span className="text-sm font-medium text-slate-700">최대 건수</span>
            <input
              value={apiMaxRows}
              onChange={(e) => setApiMaxRows(e.target.value)}
              type="number"
              min={1}
              max={10000}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
            />
          </label>
          <button
            type="button"
            onClick={syncApi}
            disabled={apiSyncing}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
          >
            {apiSyncing ? "동기화 중..." : "OpenAPI 동기화"}
          </button>
        </div>
        {apiError ? <div className="mt-3 text-sm text-red-600">{apiError}</div> : null}
        {apiResult ? (
          <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-700">
            전체 {apiResult.total}건 · 신규 {apiResult.inserted}건 · 건너뜀 {apiResult.skipped}건 · 실패 {apiResult.failed}건
          </div>
        ) : null}
      </section>

      <section className="mt-8">
        <h2 className="text-lg font-bold text-slate-900">월별 이력 동기화</h2>
        <p className="mt-2 text-sm text-slate-600">
          회사별 사업자등록번호 필터로 최근 N개월(입사·퇴사·가입자 수)을 조회해 적재합니다. 이력이 적은 회사부터 1회 최대
          200개사까지 처리하므로 반복 실행하면 전체 이력이 채워집니다.
        </p>
        <div className="mt-4 flex flex-wrap items-end gap-3 rounded-lg border border-slate-200 bg-white p-5">
          <label className="block w-32">
            <span className="text-sm font-medium text-slate-700">개월 수</span>
            <input
              value={historyMonths}
              onChange={(e) => setHistoryMonths(e.target.value)}
              type="number"
              min={1}
              max={36}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
            />
          </label>
          <label className="block w-40">
            <span className="text-sm font-medium text-slate-700">최대 회사 수</span>
            <input
              value={historyLimit}
              onChange={(e) => setHistoryLimit(e.target.value)}
              type="number"
              min={1}
              max={200}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
            />
          </label>
          <button
            type="button"
            onClick={syncHistory}
            disabled={historyBusy}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
          >
            {historyBusy ? "동기화 중..." : "이력 동기화 실행"}
          </button>
        </div>
        {historyError ? <div className="mt-3 text-sm text-red-600">{historyError}</div> : null}
        {historyResult ? (
          <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-700">
            전체 {historyResult.total}건 · 신규 {historyResult.inserted}건 · 건너뜀 {historyResult.skipped}건 · 실패 {historyResult.failed}건
          </div>
        ) : null}
      </section>

      <h2 className="mt-8 text-lg font-bold text-slate-900">CSV 적재</h2>
      <form onSubmit={submit} className="mt-3 space-y-4 rounded-lg border border-slate-200 bg-white p-5">
        <label className="block">
          <span className="text-sm font-medium text-slate-700">CSV 파일 경로 (서버 로컬)</span>
          <input
            value={filePath}
            onChange={(e) => setFilePath(e.target.value)}
            placeholder="/home/ubuntu/sh-platform/data/nps-202612.csv"
            required
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
          />
        </label>
        <label className="block">
          <span className="text-sm font-medium text-slate-700">기준년월 (yyyyMM)</span>
          <input
            value={referenceYyyymm}
            onChange={(e) => setReferenceYyyymm(e.target.value)}
            placeholder="202612"
            pattern="\d{6}"
            required
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
          />
        </label>
        <button
          type="submit"
          disabled={busy}
          className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
        >
          {busy ? "적재 중..." : "적재 실행"}
        </button>
      </form>

      {error ? <div className="mt-4 text-sm text-red-600">{error}</div> : null}
      {result ? (
        <div className="mt-4 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-700">
          전체 {result.total}건 · 신규 {result.inserted}건 · 건너뜀 {result.skipped}건 · 실패 {result.failed}건
        </div>
      ) : null}

      <section className="mt-8">
        <h2 className="text-lg font-bold text-slate-900">주소 지오코딩</h2>
        <p className="mt-2 text-sm text-slate-600">
          좌표가 없는 회사 주소를 Naver Geocoding API로 변환합니다. 호출당 최대 200건까지 처리하며, 남은 건수가 0이 될 때까지 반복 실행합니다.
        </p>
        <div className="mt-4 flex items-end gap-3 rounded-lg border border-slate-200 bg-white p-5">
          <label className="block w-40">
            <span className="text-sm font-medium text-slate-700">처리 건수</span>
            <input
              value={geocodeLimit}
              onChange={(e) => setGeocodeLimit(e.target.value)}
              type="number"
              min={1}
              max={200}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-slate-500"
            />
          </label>
          <button
            type="button"
            onClick={runGeocode}
            disabled={geocoding}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
          >
            {geocoding ? "지오코딩 중..." : "지오코딩 실행"}
          </button>
        </div>
        {geocodeError ? <div className="mt-3 text-sm text-red-600">{geocodeError}</div> : null}
        {geocodeResult ? (
          <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4 text-sm text-slate-700">
            처리 {geocodeResult.processed}건 · 성공 {geocodeResult.matched}건 · 실패 {geocodeResult.failed}건 · 남은 대기 {geocodeResult.remaining}건
          </div>
        ) : null}
      </section>

      <SyncSection
        title="기업정보 보강 (OpenDART)"
        description="회사명으로 OpenDART corp_code를 찾아 사업자등록번호(10자리)·법인등록번호·대표자·설립일·DART 코드를 보강합니다. 금융위원회/고용·산재보험 동기화 전에 먼저 실행하세요. (최대 500건)"
        endpoint="/admin/opendart/sync"
        defaultLimit={100}
        keys={[
          ["requested", "대상"],
          ["matched", "매칭"],
          ["updated", "보강"],
          ["unmatched", "미매칭"],
          ["failed", "실패"],
        ]}
      />

      <SyncSection
        title="기업기본정보 동기화 (금융위원회)"
        description="금융위원회 기업개요 조회로 대표자·설립일·법인등록번호·업종·종업원 수를 보강합니다. 스냅샷이 없는 회사만 대상으로 합니다. (최대 200건)"
        endpoint="/admin/profiles/sync"
        defaultLimit={100}
        keys={[
          ["requested", "대상"],
          ["matched", "보강"],
          ["unmatched", "미매칭"],
          ["failed", "실패"],
        ]}
      />

      <SyncSection
        title="고용/산재보험 동기화 (근로복지공단)"
        description="사업자등록번호가 있는 회사의 고용보험·산재보험 사업장 현황(상시인원·사업장명·성립일)을 적재합니다. (최대 200건)"
        endpoint="/admin/employment-insurance/sync"
        defaultLimit={100}
        keys={[
          ["companies", "회사"],
          ["rows", "사업장"],
          ["unmatched", "미매칭"],
          ["failed", "실패"],
        ]}
      />
    </div>
  );
}
