import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { apiGet, apiPost } from "../api/client";
import { progressPercent, useSyncProgress } from "../contexts/SyncProgressContext";

type ImportResult = { total: number; inserted: number; skipped: number; failed: number };
type GeocodeResult = { processed: number; matched: number; failed: number; remaining: number; approximate: number };
type DashboardSummary = {
  companies: number;
  bizNo10: number;
  corpRegNo: number;
  dartCorpCode: number;
  representative: number;
  npsRows: number;
  npsCompanies: number;
  npsMonths: number;
  npsLatestMonth?: string | null;
  ntsSnapshots: number;
  fscProfileSnapshots: number;
  fscFinanceSnapshots: number;
  opendartSnapshots: number;
  insuranceRows: number;
  addresses: number;
  geocodedAddresses: number;
  pendingGeocode: number;
  ingestionRuns: number;
};
type RunView = {
  id: number;
  sourceCode: string;
  runType: string;
  status: string;
  startedAt?: string;
  endedAt?: string;
  totalCount?: number;
  successCount?: number;
  failCount?: number;
  message?: string;
};
type LastRun = {
  runType: string;
  status: string;
  startedAt?: string;
  endedAt?: string;
  totalCount?: number;
  successCount?: number;
  failCount?: number;
  message?: string;
};
type SyncStatus = {
  sourceCode: string;
  label: string;
  pendingCount: number;
  totalCount: number;
  lastRun?: LastRun | null;
};
type DashboardResponse = {
  summary: DashboardSummary;
  syncStatuses?: SyncStatus[];
  recentRuns: RunView[];
};
type RunPage = { content: RunView[]; total: number; page: number; size: number };

const SOURCE_OPTIONS = [
  "OPENDART",
  "FSC_CORP_BASIC",
  "NTS_BIZ_STATUS",
  "KCOMWEL",
  "FSC_FINANCE",
  "NAVER_GEOCODING",
  "NPS_OPENAPI",
  "NPS_CSV",
  "SBIZ_STORE",
];

function formatRunTime(value?: string): string {
  if (!value) return "-";
  return value.replace("T", " ").slice(0, 19);
}

function statusClass(status: string): string {
  if (status === "SUCCESS") return "bg-emerald-50 text-emerald-700 border-emerald-200";
  if (status === "PARTIAL") return "bg-amber-50 text-amber-700 border-amber-200";
  if (status === "FAILED") return "bg-red-50 text-red-700 border-red-200";
  return "bg-slate-50 text-slate-600 border-slate-200";
}

function SyncSection({
  title,
  description,
  endpoint,
  defaultLimit,
  keys,
  onFinished,
}: {
  title: string;
  description: string;
  endpoint: string;
  defaultLimit: number;
  keys: [string, string][];
  onFinished?: () => void;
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
      onFinished?.();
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
  const [dashboard, setDashboard] = useState<DashboardResponse | null>(null);
  const [dashboardError, setDashboardError] = useState("");
  const [runs, setRuns] = useState<RunView[]>([]);
  const [runsTotal, setRunsTotal] = useState(0);
  const [runsLoading, setRunsLoading] = useState(false);
  const [runsError, setRunsError] = useState("");
  const [runSource, setRunSource] = useState("");
  const [runStatus, setRunStatus] = useState("");
  const [runQueryInput, setRunQueryInput] = useState("");
  const [runQuery, setRunQuery] = useState("");
  const [runPage, setRunPage] = useState(0);
  const [runsVersion, setRunsVersion] = useState(0);
  const { status: batchStatus, startBatch: startBatchRequest, startProfileBackfill: startProfileBackfillRequest, startFullRefresh: startFullRefreshRequest } =
    useSyncProgress();
  const [batchStarting, setBatchStarting] = useState(false);
  const [batchError, setBatchError] = useState("");
  const [regionMessage, setRegionMessage] = useState("");
  const wasBatchRunning = useRef(false);

  const loadDashboard = useCallback(async () => {
    try {
      setDashboard(await apiGet<DashboardResponse>("/admin/dashboard"));
      setDashboardError("");
    } catch (err) {
      setDashboardError(err instanceof Error ? err.message : String(err));
    }
  }, []);

  const refreshAdmin = useCallback(() => {
    void loadDashboard();
    setRunsVersion((v) => v + 1);
  }, [loadDashboard]);

  useEffect(() => {
    if (isAdmin) void loadDashboard();
  }, [isAdmin, loadDashboard]);

  useEffect(() => {
    if (!isAdmin || !batchStatus?.running) return;
    const timer = window.setInterval(() => {
      void loadDashboard();
    }, 2000);
    return () => window.clearInterval(timer);
  }, [isAdmin, batchStatus?.running, loadDashboard]);

  useEffect(() => {
    if (wasBatchRunning.current && batchStatus && !batchStatus.running) refreshAdmin();
    wasBatchRunning.current = Boolean(batchStatus?.running);
  }, [batchStatus, refreshAdmin]);

  useEffect(() => {
    if (!isAdmin) return;
    let alive = true;
    setRunsLoading(true);
    const params = new URLSearchParams({ page: String(runPage), size: "20" });
    if (runSource) params.set("source", runSource);
    if (runStatus) params.set("status", runStatus);
    if (runQuery.trim()) params.set("q", runQuery.trim());
    apiGet<RunPage>(`/admin/ingestion-runs?${params.toString()}`)
      .then((res) => {
        if (!alive) return;
        setRuns(Array.isArray(res.content) ? res.content : []);
        setRunsTotal(res.total ?? 0);
        setRunsError("");
      })
      .catch((err) => {
        if (!alive) return;
        setRunsError(err instanceof Error ? err.message : String(err));
        setRuns([]);
      })
      .finally(() => {
        if (alive) setRunsLoading(false);
      });
    return () => {
      alive = false;
    };
  }, [isAdmin, runPage, runSource, runStatus, runQuery, runsVersion]);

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
      refreshAdmin();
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
      refreshAdmin();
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
      refreshAdmin();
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
      refreshAdmin();
    }
  };

  const startBatch = async () => {
    setBatchStarting(true);
    setBatchError("");
    try {
      await startBatchRequest();
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const startProfileBackfill = async () => {
    setBatchStarting(true);
    setBatchError("");
    try {
      await startProfileBackfillRequest();
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const syncLegalDistricts = async () => {
    setBatchStarting(true);
    setBatchError("");
    setRegionMessage("");
    try {
      const res = await apiPost<{ requested: number; saved: number; pages: number }>("/admin/regions/sync", {});
      setRegionMessage(`법정동 코드 ${res.saved.toLocaleString()}건 동기화 완료`);
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const refreshRegionStats = async () => {
    setBatchStarting(true);
    setBatchError("");
    setRegionMessage("");
    try {
      const res = await apiPost<number>("/admin/regions/refresh-stats", {});
      setRegionMessage(`지도 집계 갱신 완료: ${res.toLocaleString()}행`);
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const startRegistryImport = async (sourceSystem: string) => {
    setBatchStarting(true);
    setBatchError("");
    setRegionMessage(`${sourceSystem} 파일 적재 실행 중...`);
    try {
      await apiPost(`/admin/registry/import/files?sourceSystem=${sourceSystem}`, {});
      let failures = 0;
      for (;;) {
        let st;
        try {
          st = await apiGet<{
            running: boolean;
            result?: { rows: number; saved: number; businessesCreated: number; skipped: number } | null;
            error?: string | null;
            processedRows?: number;
            savedRows?: number;
            businessesCreated?: number;
            skippedRows?: number;
            currentFile?: string | null;
          }>("/admin/registry/import/status");
          failures = 0;
        } catch (pollErr) {
          failures++;
          if (failures >= 10) throw pollErr;
          setRegionMessage("적재 실행 중... (상태 확인 재시도 중)");
          await new Promise((resolve) => setTimeout(resolve, 5000));
          continue;
        }
        if (!st.running) {
          if (st.error) throw new Error(st.error);
          const r = st.result;
          setRegionMessage(r
            ? `파일 적재 완료: 처리 ${r.rows.toLocaleString()}건 중 저장 ${r.saved.toLocaleString()}건 (신규 사업자 ${r.businessesCreated.toLocaleString()}, 스킵 ${r.skipped.toLocaleString()})`
            : "파일 적재 완료");
          break;
        }
        setRegionMessage(
          `적재 실행 중... 처리 ${(st.processedRows ?? 0).toLocaleString()}건 (저장 ${(st.savedRows ?? 0).toLocaleString()}건${st.currentFile ? `, 현재 ${st.currentFile}` : ""})`);
        await new Promise((resolve) => setTimeout(resolve, 5000));
      }
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const mapLegalCodes = async () => {
    setBatchStarting(true);
    setBatchError("");
    setRegionMessage("법정동 매핑 실행 중...");
    try {
      await apiPost("/admin/regions/map-addresses/async?useJuso=true", {});
      for (;;) {
        const st = await apiGet<{
          running: boolean;
          startedAt?: string | null;
          finishedAt?: string | null;
          result?: { requested: number; localMatched: number; jusoMatched: number; unmatched: number } | null;
          error?: string | null;
        }>("/admin/regions/map-addresses/status");
        if (!st.running) {
          if (st.error) throw new Error(st.error);
          const r = st.result;
          setRegionMessage(r
            ? `법정동 매핑 완료: 로컬 ${r.localMatched.toLocaleString()} + 주소API ${r.jusoMatched.toLocaleString()} = ${(r.localMatched + r.jusoMatched).toLocaleString()}건 (미매핑 ${r.unmatched.toLocaleString()}건)`
            : "법정동 매핑 완료");
          break;
        }
        await new Promise((resolve) => setTimeout(resolve, 3000));
      }
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const startFullRefresh = async () => {
    setBatchStarting(true);
    setBatchError("");
    try {
      await startFullRefreshRequest();
    } catch (err) {
      setBatchError(err instanceof Error ? err.message : String(err));
    } finally {
      setBatchStarting(false);
    }
  };

  const summary = dashboard?.summary;
  const syncStatuses = dashboard?.syncStatuses ?? [];
  const batchRunning = Boolean(batchStatus?.running);
  const batchPercent = progressPercent(batchStatus);
  const totalPages = Math.max(1, Math.ceil(runsTotal / 20));

  return (
    <div className="mx-auto max-w-5xl px-6 py-8">
      <h1 className="text-2xl font-bold text-slate-900">관리자 대시보드</h1>
      <p className="mt-2 text-sm text-slate-600">
        데이터 적재 현황과 동기화 실행 이력을 확인하고, 수동 동기화를 실행합니다. (관리자 전용)
      </p>
      {dashboardError ? <div className="mt-3 text-sm text-red-600">{dashboardError}</div> : null}

      <section className="mt-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">동기화 현황</h2>
            <p className="mt-1 text-sm text-slate-600">
              소스별 미처리 건수와 최근 실행 결과입니다. 전체 일괄 동기화는 미처리 건수가 줄지 않을 때까지 반복 실행합니다.
              프로필 백필은 OpenDART·FSC·NTS·보험·재무만 실행하고, 전국 새로고침은 최신 NPS 스냅샷 전체를 먼저 적재한 뒤 주소 지오코딩을 실행합니다.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={startFullRefresh}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {batchRunning ? `새로고침 실행 중... ${batchPercent}%` : "전국 스냅샷 새로고침"}
            </button>
            <button
              type="button"
              onClick={syncLegalDistricts}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-slate-600 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
            >
              법정동 코드 동기화
            </button>
            <button
              type="button"
              onClick={refreshRegionStats}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-slate-600 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
            >
              지도 집계 갱신
            </button>
            <button
              type="button"
              onClick={() => void startRegistryImport("KCOMWEL_FILE")}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-emerald-700 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-800 disabled:opacity-50"
            >
              고용산재 파일 적재
            </button>
            <button
              type="button"
              onClick={() => void startRegistryImport("SBIZ_FILE")}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-emerald-700 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-800 disabled:opacity-50"
            >
              SBIZ 파일 적재
            </button>
            <button
              type="button"
              onClick={mapLegalCodes}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-50"
            >
              주소 법정동 매핑
            </button>
            <button
              type="button"
              onClick={startProfileBackfill}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-amber-600 px-4 py-2 text-sm font-medium text-white hover:bg-amber-700 disabled:opacity-50"
            >
              {batchRunning ? `백필 실행 중... ${batchPercent}%` : "프로필 백필"}
            </button>
            <button
              type="button"
              onClick={startBatch}
              disabled={batchRunning || batchStarting}
              className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              {batchRunning ? `일괄 동기화 실행 중... ${batchPercent}%` : batchStarting ? "시작 중..." : "전체 일괄 동기화"}
            </button>
          </div>
        </div>
        {batchError ? <div className="mt-3 text-sm text-red-600">{batchError}</div> : null}
        {regionMessage ? <div className="mt-3 text-sm text-emerald-600">{regionMessage}</div> : null}
        {batchStatus && (batchRunning || batchStatus.startedAt) ? (
          <div className="mt-3 rounded-lg border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
              <span className="font-medium text-slate-800">
                {batchRunning
                  ? `${batchStatus.currentLabel ?? "준비 중"} (${batchStatus.completedSteps}/${batchStatus.totalSteps})`
                  : `최근 일괄 동기화: ${formatRunTime(batchStatus.endedAt ?? batchStatus.startedAt ?? undefined)}`}
              </span>
              <span>{batchStatus.message}</span>
            </div>
            {batchRunning ? (
              <>
                <div className="mt-2 flex flex-wrap items-center justify-between gap-1 text-[11px] text-slate-500">
                  <span>
                    {batchStatus.total && batchStatus.total > 0
                      ? `${(batchStatus.processed ?? 0).toLocaleString()} / ${batchStatus.total.toLocaleString()} ${batchStatus.unit || "건"}`
                      : `${(batchStatus.processed ?? 0).toLocaleString()} ${batchStatus.unit || "건"}`}
                  </span>
                  <span>{batchPercent}%</span>
                </div>
                <div className="mt-1 h-2 overflow-hidden rounded-full bg-slate-100">
                  <div
                    className="h-full rounded-full bg-emerald-500 transition-all"
                    style={{ width: `${batchPercent}%` }}
                  />
                </div>
                {batchStatus.detail ? (
                  <div className="mt-1 text-[11px] text-slate-400">{batchStatus.detail}</div>
                ) : null}
              </>
            ) : null}
          </div>
        ) : null}
        <div className="mt-3 overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="min-w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-500">
              <tr>
                <th className="px-3 py-2 font-medium">동기화</th>
                <th className="px-3 py-2 text-right font-medium">미처리 / 전체</th>
                <th className="px-3 py-2 font-medium">최근 실행</th>
                <th className="px-3 py-2 font-medium">메시지</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {syncStatuses.map((item) => (
                <tr key={item.sourceCode}>
                  <td className="whitespace-nowrap px-3 py-2">
                    <div className="font-medium text-slate-800">{item.label}</div>
                    <div className="text-[11px] text-slate-400">{item.sourceCode}</div>
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-right">
                    <span
                      className={
                        item.pendingCount > 0 ? "font-bold text-amber-600" : "font-bold text-emerald-600"
                      }
                    >
                      {item.pendingCount.toLocaleString()}
                    </span>
                    <span className="text-slate-500"> / {item.totalCount.toLocaleString()}</span>
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-slate-500">
                    {item.lastRun ? (
                      <>
                        <span
                          className={`inline-block rounded-full border px-2 py-0.5 text-[11px] ${statusClass(
                            item.lastRun.status,
                          )}`}
                        >
                          {item.lastRun.status}
                        </span>
                        <div className="mt-1">{formatRunTime(item.lastRun.startedAt)}</div>
                        <div className="text-[11px] text-slate-400">
                          전체 {item.lastRun.totalCount ?? 0} · 성공 {item.lastRun.successCount ?? 0} · 실패{" "}
                          {item.lastRun.failCount ?? 0}
                        </div>
                      </>
                    ) : (
                      "-"
                    )}
                  </td>
                  <td
                    className="max-w-[300px] truncate px-3 py-2 text-slate-500"
                    title={item.lastRun?.message ?? ""}
                  >
                    {item.lastRun?.message || "-"}
                  </td>
                </tr>
              ))}
              {syncStatuses.length === 0 ? (
                <tr>
                  <td colSpan={4} className="px-3 py-6 text-center text-slate-500">
                    동기화 현황을 불러오는 중...
                  </td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </section>

      {summary ? (
        <section className="mt-6">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-slate-900">데이터 현황</h2>
            <button
              type="button"
              onClick={refreshAdmin}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs text-slate-600 hover:border-slate-500"
            >
              새로고침
            </button>
          </div>
          <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {[
              { label: "회사", value: summary.companies },
              { label: "사업자번호(10자리)", value: summary.bizNo10, sub: `/ 전체 ${summary.companies.toLocaleString()}` },
              { label: "법인등록번호", value: summary.corpRegNo },
              { label: "DART 코드", value: summary.dartCorpCode },
              { label: "대표자", value: summary.representative },
              { label: "OpenDART 스냅샷", value: summary.opendartSnapshots },
              { label: "NTS 스냅샷", value: summary.ntsSnapshots },
              { label: "FSC 기업정보", value: summary.fscProfileSnapshots },
              { label: "FSC 재무", value: summary.fscFinanceSnapshots },
              { label: "고용/산재보험", value: summary.insuranceRows },
              {
                label: "NPS 행",
                value: summary.npsRows,
                sub: `${summary.npsCompanies.toLocaleString()}개사 · ${summary.npsMonths}개월${
                  summary.npsLatestMonth ? ` · ${summary.npsLatestMonth}` : ""
                }`,
              },
              {
                label: "좌표 성공",
                value: summary.geocodedAddresses,
                sub: `미변환 ${summary.pendingGeocode.toLocaleString()} / 전체 ${summary.addresses.toLocaleString()}`,
              },
              { label: "동기화 실행 기록", value: summary.ingestionRuns },
            ].map((card) => (
              <div key={card.label} className="rounded-lg border border-slate-200 bg-white p-4">
                <div className="text-xs text-slate-500">{card.label}</div>
                <div className="mt-1 text-xl font-bold text-slate-900">{card.value.toLocaleString()}</div>
                {card.sub ? <div className="mt-1 text-[11px] text-slate-500">{card.sub}</div> : null}
              </div>
            ))}
          </div>
        </section>
      ) : null}

      <section className="mt-8">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">동기화 실행 이력</h2>
          <span className="text-xs text-slate-500">{runsTotal.toLocaleString()}건</span>
        </div>
        <div className="mt-3 flex flex-wrap items-end gap-2">
          <label className="block">
            <span className="text-xs text-slate-500">출처</span>
            <select
              value={runSource}
              onChange={(e) => {
                setRunSource(e.target.value);
                setRunPage(0);
              }}
              className="mt-1 block rounded-lg border border-slate-300 bg-white px-2 py-2 text-xs outline-none focus:border-slate-500"
            >
              <option value="">전체</option>
              {SOURCE_OPTIONS.map((source) => (
                <option key={source} value={source}>
                  {source}
                </option>
              ))}
            </select>
          </label>
          <label className="block">
            <span className="text-xs text-slate-500">상태</span>
            <select
              value={runStatus}
              onChange={(e) => {
                setRunStatus(e.target.value);
                setRunPage(0);
              }}
              className="mt-1 block rounded-lg border border-slate-300 bg-white px-2 py-2 text-xs outline-none focus:border-slate-500"
            >
              <option value="">전체</option>
              <option value="SUCCESS">SUCCESS</option>
              <option value="PARTIAL">PARTIAL</option>
              <option value="FAILED">FAILED</option>
              <option value="RUNNING">RUNNING</option>
            </select>
          </label>
          <label className="block min-w-[180px] flex-1">
            <span className="text-xs text-slate-500">검색</span>
            <input
              value={runQueryInput}
              onChange={(e) => setRunQueryInput(e.target.value)}
              placeholder="출처 · 메시지"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-xs outline-none focus:border-slate-500"
            />
          </label>
          <button
            type="button"
            onClick={() => {
              setRunQuery(runQueryInput);
              setRunPage(0);
            }}
            className="rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white hover:bg-slate-700"
          >
            검색
          </button>
          <button
            type="button"
            onClick={() => {
              setRunSource("");
              setRunStatus("");
              setRunQueryInput("");
              setRunQuery("");
              setRunPage(0);
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-600 hover:border-slate-500"
          >
            초기화
          </button>
        </div>

        {runsError ? <div className="mt-3 text-sm text-red-600">{runsError}</div> : null}
        <div className="mt-3 overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="min-w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-500">
              <tr>
                <th className="px-3 py-2 font-medium">출처</th>
                <th className="px-3 py-2 font-medium">유형</th>
                <th className="px-3 py-2 font-medium">상태</th>
                <th className="px-3 py-2 font-medium">시작</th>
                <th className="px-3 py-2 font-medium">종료</th>
                <th className="px-3 py-2 text-right font-medium">전체</th>
                <th className="px-3 py-2 text-right font-medium">성공</th>
                <th className="px-3 py-2 text-right font-medium">실패</th>
                <th className="px-3 py-2 font-medium">메시지</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200">
              {runs.map((run) => (
                <tr key={run.id}>
                  <td className="whitespace-nowrap px-3 py-2 font-medium text-slate-800">{run.sourceCode}</td>
                  <td className="whitespace-nowrap px-3 py-2 text-slate-500">{run.runType}</td>
                  <td className="whitespace-nowrap px-3 py-2">
                    <span className={`inline-block rounded-full border px-2 py-0.5 text-[11px] ${statusClass(run.status)}`}>
                      {run.status}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-slate-500">{formatRunTime(run.startedAt)}</td>
                  <td className="whitespace-nowrap px-3 py-2 text-slate-500">{formatRunTime(run.endedAt)}</td>
                  <td className="px-3 py-2 text-right text-slate-600">{run.totalCount ?? "-"}</td>
                  <td className="px-3 py-2 text-right text-slate-600">{run.successCount ?? "-"}</td>
                  <td className="px-3 py-2 text-right text-slate-600">{run.failCount ?? "-"}</td>
                  <td className="max-w-[260px] truncate px-3 py-2 text-slate-500" title={run.message ?? ""}>
                    {run.message || "-"}
                  </td>
                </tr>
              ))}
              {!runsLoading && runs.length === 0 ? (
                <tr>
                  <td colSpan={9} className="px-3 py-6 text-center text-slate-500">
                    동기화 실행 이력이 없습니다.
                  </td>
                </tr>
              ) : null}
              {runsLoading ? (
                <tr>
                  <td colSpan={9} className="px-3 py-6 text-center text-slate-500">
                    불러오는 중...
                  </td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
        <div className="mt-2 flex items-center justify-end gap-2 text-xs text-slate-500">
          <button
            type="button"
            disabled={runPage <= 0 || runsLoading}
            onClick={() => setRunPage((p) => Math.max(0, p - 1))}
            className="rounded border border-slate-300 bg-white px-2 py-1 disabled:opacity-40"
          >
            이전
          </button>
          <span>
            {runPage + 1} / {totalPages}
          </span>
          <button
            type="button"
            disabled={runPage + 1 >= totalPages || runsLoading}
            onClick={() => setRunPage((p) => p + 1)}
            className="rounded border border-slate-300 bg-white px-2 py-1 disabled:opacity-40"
          >
            다음
          </button>
        </div>
      </section>

      <h2 className="mt-10 text-lg font-bold text-slate-900">동기화 실행</h2>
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
          좌표가 없는 회사 주소를 Naver Geocoding API로 변환합니다. 건물번호가 없어 정확 매칭이 안 되면 우편번호 중심점(근사
          좌표)을 사용합니다. 호출당 최대 200건까지 처리하며, 미변환 건수가 0이 될 때까지 반복 실행합니다. 우편번호 중심점은
          배치 중 백그라운드에서 순차 수집되므로 준비 후 재실행하면 근사 좌표로 변환됩니다.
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
            처리 {geocodeResult.processed}건 · 성공 {geocodeResult.matched}건(근사 {geocodeResult.approximate}건) · 실패 {geocodeResult.failed}건 · 남은 미변환 {geocodeResult.remaining}건
          </div>
        ) : null}
      </section>

      <SyncSection
        title="기업정보 보강 (OpenDART)"
        description="회사명으로 OpenDART corp_code를 찾아 사업자등록번호(10자리)·법인등록번호·대표자·설립일·DART 코드를 보강합니다. 금융위원회/고용·산재보험 동기화 전에 먼저 실행하세요. (최대 500건)"
        endpoint="/admin/opendart/sync"
        onFinished={refreshAdmin}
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
        onFinished={refreshAdmin}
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
        onFinished={refreshAdmin}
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
