import { useState, type FormEvent } from "react";
import { apiPost } from "../api/client";

type ImportResult = { total: number; inserted: number; skipped: number; failed: number };
type GeocodeResult = { processed: number; matched: number; failed: number; remaining: number };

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
        서버 로컬에 업로드된 국민연금 사업장 CSV 파일을 적재합니다. (관리자 전용, 멱등 적재)
      </p>

      <form onSubmit={submit} className="mt-6 space-y-4 rounded-lg border border-slate-200 bg-white p-5">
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
    </div>
  );
}
