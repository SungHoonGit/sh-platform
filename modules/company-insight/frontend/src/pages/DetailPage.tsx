import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { apiGet } from "../api/client";
import { pushRecent } from "../recent";

type Address = {
  addressType: string;
  addressText: string;
  workplaceName?: string | null;
  postalCode?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  geocodeSource?: string | null;
  primary: boolean;
};
type EmploymentPoint = {
  referenceYyyymm: string;
  employeeCount?: number | null;
  subscriberCount?: number | null;
  newJoinCount?: number | null;
  lostJoinCount?: number | null;
  monthlyCharge?: number | null;
};
type BusinessStatus = {
  status?: string | null;
  taxType?: string | null;
  taxTypeCd?: string | null;
  endDate?: string | null;
  taxTypeChangeDate?: string | null;
  checkedAt?: string | null;
};
type FinancialInfo = {
  bizYear?: string | null;
  statementType?: string | null;
  baseDate?: string | null;
  collectedAt?: string | null;
  fields: Record<string, unknown>;
};
type InsuranceCoverage = {
  insuranceType: string;
  workplaceName?: string | null;
  permanentCount?: number | null;
  addressText?: string | null;
  establishedDate?: string | null;
  joinType?: string | null;
};
type Detail = {
  id: number;
  displayName: string;
  bizNo?: string | null;
  corpRegNo?: string | null;
  dartCorpCode?: string | null;
  representativeName?: string | null;
  companyStatus?: string | null;
  foundedDate?: string | null;
  employeeCount?: number | null;
  industryName?: string | null;
  addresses: Address[];
  employmentTrend: EmploymentPoint[];
  businessStatus?: BusinessStatus | null;
  financial?: FinancialInfo | null;
  insuranceCoverage?: InsuranceCoverage[] | null;
};

const STATUS_LABEL: Record<string, string> = {
  ACTIVE: "영업 중",
  SUSPENDED: "휴업",
  CLOSED: "폐업",
  UNREGISTERED: "미등록",
};

function formatBizNo(bizNo?: string | null): string {
  if (!bizNo) return "";
  const d = bizNo.replace(/[^0-9]/g, "");
  return d.length === 10 ? `${d.slice(0, 3)}-${d.slice(3, 5)}-${d.slice(5)}` : bizNo;
}

function formatYyyymm(v: string): string {
  return v.length === 6 ? `${v.slice(0, 4)}.${v.slice(4)}` : v;
}

function formatNumber(v?: number | null): string {
  return v == null ? "-" : v.toLocaleString("ko-KR");
}

const FINANCIAL_ORDER = [
  "매출액",
  "영업이익",
  "당기순이익",
  "자산총계",
  "부채총계",
  "자본총계",
  "매출원가",
  "판매비와관리비",
  "인건비",
  "영업외수익",
  "영업외비용",
  "법인세비용",
];

function formatFinValue(v: unknown): string {
  if (typeof v === "number") return v.toLocaleString("ko-KR");
  if (typeof v === "string" && /^-?[\d.]+$/.test(v.trim())) {
    const n = Number(v.trim());
    return Number.isFinite(n) ? n.toLocaleString("ko-KR") : v;
  }
  return typeof v === "object" && v !== null ? JSON.stringify(v) : String(v);
}

function Row({ label, value }: { label: string; value?: string | number | null }) {
  return (
    <div className="flex justify-between gap-4 border-b border-slate-100 py-2 last:border-b-0">
      <span className="shrink-0 text-slate-500">{label}</span>
      <span className="text-right font-medium text-slate-900">{value == null || value === "" ? "-" : value}</span>
    </div>
  );
}

function Card({ title, note, children }: { title: string; note?: string; children: ReactNode }) {
  return (
    <section className="rounded-lg border border-slate-200 bg-white p-5">
      <div className="flex items-baseline justify-between gap-3">
        <h2 className="text-base font-semibold text-slate-900">{title}</h2>
        {note ? <span className="text-xs text-slate-400">{note}</span> : null}
      </div>
      <div className="mt-3 text-sm">{children}</div>
    </section>
  );
}

export default function DetailPage({ id }: { id: number }) {
  const [detail, setDetail] = useState<Detail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [showAllAddresses, setShowAllAddresses] = useState(false);

  useEffect(() => {
    let alive = true;
    setLoading(true);
    setError("");
    setShowAllAddresses(false);
    apiGet<Detail>(`/companies/${id}`)
      .then((data) => {
        if (!alive) return;
        setDetail(data);
        pushRecent({ id: data.id, displayName: data.displayName, bizNo: data.bizNo ?? undefined });
      })
      .catch(() => {
        if (alive) setError("회사 정보를 불러오지 못했습니다. 로그인 상태를 확인해 주세요.");
      })
      .finally(() => {
        if (alive) setLoading(false);
      });
    return () => {
      alive = false;
    };
  }, [id]);

  if (loading) return <div className="mx-auto max-w-5xl px-6 py-8 text-sm text-slate-500">불러오는 중...</div>;
  if (error || !detail) {
    return (
      <div className="mx-auto max-w-5xl px-6 py-8">
        <div className="text-sm text-red-600">{error || "회사 정보가 없습니다."}</div>
        <a href="/company/" className="mt-4 inline-block text-sm text-slate-600 underline">
          검색으로 돌아가기
        </a>
      </div>
    );
  }

  const trend = [...detail.employmentTrend].reverse();
  const maxSubscribers = Math.max(1, ...trend.map((t) => t.subscriberCount ?? 0));
  const statusLabel = detail.businessStatus?.status || STATUS_LABEL[detail.companyStatus ?? ""] || detail.companyStatus;
  const latestNps = trend.length > 0 ? (trend[trend.length - 1].subscriberCount ?? trend[trend.length - 1].employeeCount) : null;
  const insurances = detail.insuranceCoverage ?? [];
  const insuranceLabel: Record<string, string> = { "1": "산재보험", "2": "고용보험" };
  const visibleAddresses = showAllAddresses ? detail.addresses : detail.addresses.slice(0, 2);

  return (
    <div className="mx-auto max-w-5xl px-6 py-8">
      <a href="/company/" className="text-sm text-slate-500 hover:underline">
        ← 검색
      </a>
      <div className="mt-3 flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-bold text-slate-900">{detail.displayName}</h1>
        {statusLabel ? (
          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">{statusLabel}</span>
        ) : null}
      </div>
      <div className="mt-1 text-sm text-slate-500">
        {[formatBizNo(detail.bizNo), detail.industryName].filter(Boolean).join(" · ") || "기본 정보 없음"}
      </div>

      <div className="mt-6 grid gap-4 md:grid-cols-2">
        <Card title="기본 정보">
          <Row label="상호명" value={detail.displayName} />
          <Row label="사업자등록번호" value={formatBizNo(detail.bizNo)} />
          <Row label="대표자" value={detail.representativeName} />
          <Row label="개업일" value={detail.foundedDate} />
          <Row label="법인등록번호" value={detail.corpRegNo} />
          <Row label="업종" value={detail.industryName} />
          <Row label="종업원 수" value={detail.employeeCount == null ? null : formatNumber(detail.employeeCount) + "명"} />
          <Row label="DART 코드" value={detail.dartCorpCode} />
        </Card>

        <Card title="사업자 상태" note={detail.businessStatus?.checkedAt ? `확인 ${detail.businessStatus.checkedAt.slice(0, 10)}` : undefined}>
          <Row label="영업 상태" value={statusLabel} />
          <Row label="과세 유형" value={detail.businessStatus?.taxType} />
          <Row label="과세유형 전환일" value={detail.businessStatus?.taxTypeChangeDate} />
          <Row label="폐업일" value={detail.businessStatus?.endDate} />
          {!detail.businessStatus ? <div className="pt-2 text-xs text-slate-400">국세청 상태 조회 이력이 없습니다.</div> : null}
        </Card>

        <Card title="사업장 주소" note={`${detail.addresses.length}건`}>
          {detail.addresses.length === 0 ? (
            <div className="text-slate-500">등록된 주소가 없습니다.</div>
          ) : (
            <>
              <ul className="space-y-2">
                {visibleAddresses.map((a, i) => (
                  <li key={i} className="rounded-md border border-slate-100 p-3">
                    <div className="flex flex-wrap items-center gap-2">
                      {a.primary ? <span className="rounded bg-slate-900 px-1.5 py-0.5 text-[10px] text-white">대표</span> : null}
                      {a.workplaceName ? <span className="text-sm font-medium text-slate-900">{a.workplaceName}</span> : null}
                      <span className="text-xs text-slate-400">{a.addressType}</span>
                      {a.postalCode ? <span className="text-xs text-slate-400">({a.postalCode})</span> : null}
                    </div>
                    <div className="mt-1 text-slate-900">{a.addressText}</div>
                    {a.latitude != null && a.longitude != null ? (
                      <div className="mt-1 text-xs text-slate-400">
                        좌표 {a.latitude.toFixed(5)}, {a.longitude.toFixed(5)}
                        {a.geocodeSource === "OSM_NOMINATIM_POSTAL" ? " (우편번호 중심점 근사)" : ""}
                      </div>
                    ) : (
                      <div className="mt-1 text-xs text-slate-400">좌표 미변환</div>
                    )}
                  </li>
                ))}
              </ul>
              {detail.addresses.length > 2 ? (
                <button
                  type="button"
                  onClick={() => setShowAllAddresses((v) => !v)}
                  className="mt-3 text-xs text-slate-600 underline"
                >
                  {showAllAddresses ? "접기" : `${detail.addresses.length - 2}건 더 보기`}
                </button>
              ) : null}
            </>
          )}
        </Card>

        <Card title="보험별 인원" note="국민연금 · 근로복지공단">
          <Row
            label="국민연금 가입자수"
            value={latestNps == null ? null : `${formatNumber(latestNps)}명`}
          />
          {insurances.map((ins) => (
            <Row
              key={ins.insuranceType}
              label={insuranceLabel[ins.insuranceType] ?? `보험 ${ins.insuranceType}`}
              value={ins.permanentCount == null ? null : `${formatNumber(ins.permanentCount)}명`}
            />
          ))}
          {insurances.length === 0 ? (
            <div className="pt-2 text-xs text-slate-400">고용/산재보험 데이터가 없습니다. (근로복지공단 동기화 후 표시됩니다)</div>
          ) : null}
        </Card>

        <Card title="등기 정보" note="외부 확인 필요">
          <p className="text-slate-600">
            등기부등본(임원·자본금·주식수)은 공개 OpenAPI로 제공되지 않습니다. 법원 인터넷등기소에서 열람·발급해 확인해 주세요.
          </p>
        </Card>
      </div>

      <div className="mt-4">
        <Card title="사업 규모 / 재무" note={detail.financial?.collectedAt ? `수집 ${detail.financial.collectedAt.slice(0, 10)}` : undefined}>
          {!detail.financial ? (
            <div className="text-slate-500">재무 데이터가 없습니다. (금융위원회 재무 동기화 후 표시됩니다)</div>
          ) : (
            <>
              <div className="mb-3 flex flex-wrap gap-2 text-xs text-slate-500">
                {detail.financial.bizYear ? <span>사업연도 {detail.financial.bizYear}</span> : null}
                {detail.financial.statementType ? <span>{detail.financial.statementType}</span> : null}
                {detail.financial.baseDate ? <span>기준일 {detail.financial.baseDate}</span> : null}
              </div>
              <div className="grid gap-x-6 gap-y-1 md:grid-cols-2">
                {Object.entries(detail.financial.fields)
                  .sort(([a], [b]) => {
                    const ia = FINANCIAL_ORDER.indexOf(a);
                    const ib = FINANCIAL_ORDER.indexOf(b);
                    return (ia === -1 ? 999 : ia) - (ib === -1 ? 999 : ib);
                  })
                  .map(([k, v]) => (
                    <Row key={k} label={k} value={formatFinValue(v)} />
                  ))}
              </div>
            </>
          )}
        </Card>
      </div>

      <div className="mt-4">
        <Card title="인원 추이" note={`최근 ${trend.length}개월 · 국민연금공단`}>
          {trend.length === 0 ? (
            <div className="text-slate-500">인원 추이 데이터가 없습니다. (NPS 적재 후 표시됩니다)</div>
          ) : (
            <>
              <div className="flex h-40 items-end gap-1 overflow-x-auto">
                {trend.map((t) => (
                  <div key={t.referenceYyyymm} className="flex min-w-6 flex-1 flex-col items-center justify-end gap-1" title={`${formatYyyymm(t.referenceYyyymm)}: ${formatNumber(t.subscriberCount)}명`}>
                    <div
                      className="w-full rounded-t bg-slate-700"
                      style={{ height: `${Math.max(2, Math.round(((t.subscriberCount ?? 0) / maxSubscribers) * 120))}px` }}
                    />
                    <span className="text-[10px] text-slate-400">{t.referenceYyyymm.slice(2, 4)}.{t.referenceYyyymm.slice(4)}</span>
                  </div>
                ))}
              </div>
              <div className="mt-2 text-xs text-slate-400">
                각 막대는 해당 월 말 기준 가입자 스냅샷입니다 (누적치가 아닙니다). 사업장이 여러 곳이면 합산됩니다.
              </div>
              <div className="mt-4 overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="text-slate-500">
                    <tr>
                      <th className="py-1.5 pr-3 font-medium">기준월</th>
                      <th className="py-1.5 pr-3 font-medium">가입자수</th>
                      <th className="py-1.5 pr-3 font-medium">취득</th>
                      <th className="py-1.5 pr-3 font-medium">상실</th>
                      <th className="py-1.5 font-medium">고지금액</th>
                    </tr>
                  </thead>
                  <tbody>
                    {[...trend].reverse().map((t) => (
                      <tr key={t.referenceYyyymm} className="border-t border-slate-100">
                        <td className="py-1.5 pr-3">{formatYyyymm(t.referenceYyyymm)}</td>
                        <td className="py-1.5 pr-3">{formatNumber(t.subscriberCount ?? t.employeeCount)}</td>
                        <td className="py-1.5 pr-3">{formatNumber(t.newJoinCount)}</td>
                        <td className="py-1.5 pr-3">{formatNumber(t.lostJoinCount)}</td>
                        <td className="py-1.5">{formatNumber(t.monthlyCharge)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </Card>
      </div>
    </div>
  );
}
