import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { apiGet } from "../api/client";

type MapPoint = {
  companyId: number;
  displayName: string;
  latitude: number;
  longitude: number;
  addressText?: string | null;
  buildingKey?: string | null;
  companyStatus?: string | null;
  industryName?: string | null;
  employeeCount?: number | null;
};
type MapCluster = {
  level: string;
  regionCode: string;
  regionName: string;
  count: number;
  latitude: number | null;
  longitude: number | null;
};
type SearchType = "ALL" | "NAME" | "BIZ_NO" | "ADDRESS" | "INDUSTRY";

const SEARCH_TYPES: { value: SearchType; label: string }[] = [
  { value: "ALL", label: "전체" },
  { value: "NAME", label: "회사명" },
  { value: "BIZ_NO", label: "사업자번호" },
  { value: "ADDRESS", label: "주소" },
  { value: "INDUSTRY", label: "업종" },
];

const SEARCH_TYPE_VALUES = SEARCH_TYPES.map((option) => option.value);
const MAP_POINT_LIMIT = 500;
const CLUSTER_GRID_SIZE = 64;
const AREA_CLUSTER_MAX_ZOOM = 14;
const SEARCH_FOCUS_ZOOM = 15;
const DEFAULT_CENTER = { lat: 37.5665, lng: 126.978 };
const DEFAULT_ZOOM = 7;
const STATUS_LABEL: Record<string, string> = {
  ACTIVE: "영업 중",
  SUSPENDED: "휴업",
  CLOSED: "폐업",
  UNREGISTERED: "미등록",
};

interface NaverLatLng {
  lat(): number;
  lng(): number;
}
interface NaverBounds {
  getMin(): NaverLatLng;
  getMax(): NaverLatLng;
}
interface NaverPoint {
  x: number;
  y: number;
}
interface NaverProjection {
  fromCoordToOffset(position: unknown): NaverPoint;
}
interface NaverMapInstance {
  getBounds(): NaverBounds;
  getZoom(): number;
  getProjection(): NaverProjection;
  getCenter(): NaverLatLng;
  morph(position: unknown, zoom: number): void;
  setCenter(position: unknown): void;
  setZoom(level: number): void;
}
interface NaverMarker {
  setMap(map: unknown | null): void;
}
interface NaverMapsApi {
  maps: {
    Map: new (el: HTMLElement, opts: Record<string, unknown>) => NaverMapInstance;
    LatLng: new (lat: number, lng: number) => unknown;
    Point: new (x: number, y: number) => unknown;
    Size: new (width: number, height: number) => unknown;
    Marker: new (opts: { position: unknown; map?: unknown | null; title?: string; icon?: unknown }) => NaverMarker;
    Event: { addListener(target: unknown, event: string, listener: () => void): void };
  };
}

declare global {
  interface Window {
    naver?: NaverMapsApi;
  }
}

type AppliedSearch = { q: string; type: SearchType };
type MapHash = { lat?: number; lng?: number; z?: number; building?: string; company?: number };
type ClusterKind = "area" | "building";
type MarkerGroup = { kind: ClusterKind; points: MapPoint[] };
type ClusterStyle = { size: number; bg: string; shape: "circle" | "square" };

function readSearch(): AppliedSearch {
  const params = new URLSearchParams(window.location.search);
  const raw = (params.get("type") ?? "ALL").toUpperCase();
  const type = SEARCH_TYPE_VALUES.includes(raw as SearchType) ? (raw as SearchType) : "ALL";
  return { q: (params.get("q") ?? "").trim(), type };
}

function readHash(): MapHash {
  const params = new URLSearchParams(window.location.hash.replace(/^#/, ""));
  const numberValue = (key: string): number | undefined => {
    const raw = params.get(key);
    if (raw == null || raw === "") return undefined;
    const value = Number(raw);
    return Number.isFinite(value) ? value : undefined;
  };
  return {
    lat: numberValue("lat"),
    lng: numberValue("lng"),
    z: numberValue("z"),
    building: params.get("building") || undefined,
    company: numberValue("company"),
  };
}

function buildingKeyOf(point: MapPoint): string {
  if (point.buildingKey) return point.buildingKey;
  return `${point.latitude.toFixed(5)},${point.longitude.toFixed(5)}`;
}

function statusLabel(status?: string | null): string {
  if (!status) return "상태 미확인";
  return STATUS_LABEL[status] ?? status;
}

function formatNumber(value: number): string {
  return value.toLocaleString("ko-KR");
}

function clusterStyle(kind: ClusterKind, count: number): ClusterStyle {
  if (kind === "building") {
    if (count >= 50) return { size: 48, bg: "#065f46", shape: "square" };
    if (count >= 10) return { size: 42, bg: "#0f766e", shape: "square" };
    return { size: 36, bg: "#14b8a6", shape: "square" };
  }
  if (count >= 200) return { size: 56, bg: "#dc2626", shape: "circle" };
  if (count >= 50) return { size: 48, bg: "#d97706", shape: "circle" };
  if (count >= 10) return { size: 42, bg: "#2563eb", shape: "circle" };
  return { size: 36, bg: "#64748b", shape: "circle" };
}

function clusterIcon(kind: ClusterKind, count: number): { content: string; style: ClusterStyle } {
  const style = clusterStyle(kind, count);
  const label = kind === "building" ? `${count}곳` : count >= 10000 ? `${Math.round(count / 1000)}k` : formatNumber(count);
  const radius = style.shape === "circle" ? "9999px" : "8px";
  const content = `<div style="cursor:pointer;display:flex;align-items:center;justify-content:center;width:${style.size}px;height:${style.size}px;border-radius:${radius};background:${style.bg};color:#fff;font-size:11px;font-weight:700;border:2px solid #fff;box-shadow:0 1px 5px rgba(0,0,0,0.35)">${label}</div>`;
  return { content, style };
}

let sdkPromise: Promise<NaverMapsApi> | null = null;

function loadNaverMaps(clientId: string): Promise<NaverMapsApi> {
  if (window.naver?.maps) return Promise.resolve(window.naver);
  if (!sdkPromise) {
    sdkPromise = new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src = `https://oapi.map.naver.com/openapi/v3/maps.js?ncpKeyId=${encodeURIComponent(clientId)}`;
      script.async = true;
      script.onload = () => (window.naver?.maps ? resolve(window.naver) : reject(new Error("SDK_LOAD_FAILED")));
      script.onerror = () => reject(new Error("SDK_LOAD_FAILED"));
      document.head.appendChild(script);
    });
  }
  return sdkPromise;
}

export default function MapPage() {
  const [initialHash] = useState<MapHash>(() => readHash());
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<NaverMapInstance | null>(null);
  const mapsRef = useRef<NaverMapsApi["maps"] | null>(null);
  const markersRef = useRef<NaverMarker[]>([]);
  const pointsRef = useRef<MapPoint[]>([]);
  const appliedRef = useRef<AppliedSearch>(readSearch());
  const selectedBuildingRef = useRef<string | null>(initialHash.building ?? null);
  const selectedCompanyIdRef = useRef<number | null>(initialHash.company ?? null);
  const viewportSeqRef = useRef(0);
  const searchSeqRef = useRef(0);

  const [clientId, setClientId] = useState("");
  const [configLoading, setConfigLoading] = useState(true);
  const [mapReady, setMapReady] = useState(false);
  const [status, setStatus] = useState("");
  const [points, setPoints] = useState<MapPoint[]>([]);
  const [applied, setApplied] = useState<AppliedSearch>(() => readSearch());
  const [q, setQ] = useState(applied.q);
  const [type, setType] = useState<SearchType>(applied.type);
  const [selectedBuilding, setSelectedBuilding] = useState<string | null>(initialHash.building ?? null);
  const [selectedCompanyId, setSelectedCompanyId] = useState<number | null>(initialHash.company ?? null);
  const [viewportLimited, setViewportLimited] = useState(false);
  const [clusterCount, setClusterCount] = useState<number | null>(null);

  useEffect(() => {
    appliedRef.current = applied;
  }, [applied]);

  useEffect(() => {
    let alive = true;
    apiGet<{ naverMapClientId?: string }>("/config/ui")
      .then((cfg) => {
        if (alive) setClientId(cfg.naverMapClientId ?? "");
      })
      .catch(() => {
        if (alive) setStatus("UI 설정을 불러오지 못했습니다.");
      })
      .finally(() => {
        if (alive) setConfigLoading(false);
      });
    return () => {
      alive = false;
    };
  }, []);

  const buildHash = useCallback((building: string | null, companyId: number | null): string => {
    const map = mapRef.current;
    if (!map) return "";
    const center = map.getCenter();
    const params = new URLSearchParams();
    params.set("lat", center.lat().toFixed(7));
    params.set("lng", center.lng().toFixed(7));
    params.set("z", String(map.getZoom()));
    if (building) params.set("building", building);
    if (companyId != null) params.set("company", String(companyId));
    return `#${params.toString()}`;
  }, []);

  const updateHash = useCallback(
    (building: string | null, companyId: number | null) => {
      const hash = buildHash(building, companyId);
      if (!hash) return;
      window.history.replaceState(null, "", `/company/map${window.location.search}${hash}`);
    },
    [buildHash],
  );

  const select = useCallback(
    (building: string | null, companyId: number | null) => {
      selectedBuildingRef.current = building;
      selectedCompanyIdRef.current = companyId;
      setSelectedBuilding(building);
      setSelectedCompanyId(companyId);
      updateHash(building, companyId);
    },
    [updateHash],
  );

  const renderPoints = useCallback(
    (next: MapPoint[], focusFirst: boolean) => {
      const maps = mapsRef.current;
      const map = mapRef.current;
      if (!maps || !map) return;

      markersRef.current.forEach((marker) => marker.setMap(null));
      markersRef.current = [];
      pointsRef.current = next;

      const zoom = map.getZoom();
      const groups = new Map<string, MarkerGroup>();
      next.forEach((point) => {
        let key: string;
        let kind: ClusterKind;
        if (zoom <= AREA_CLUSTER_MAX_ZOOM) {
          const offset = map.getProjection().fromCoordToOffset(new maps.LatLng(point.latitude, point.longitude));
          key = `a:${Math.floor(offset.x / CLUSTER_GRID_SIZE)}:${Math.floor(offset.y / CLUSTER_GRID_SIZE)}`;
          kind = "area";
        } else {
          key = `b:${buildingKeyOf(point)}`;
          kind = "building";
        }
        const group = groups.get(key);
        if (group) group.points.push(point);
        else groups.set(key, { kind, points: [point] });
      });

      markersRef.current = Array.from(groups.values()).map(({ kind, points: group }) => {
        if (group.length === 1) {
          const point = group[0];
          const marker = new maps.Marker({
            position: new maps.LatLng(point.latitude, point.longitude),
            map,
            title: point.displayName,
          });
          maps.Event.addListener(marker, "click", () => {
            select(buildingKeyOf(point), point.companyId);
          });
          return marker;
        }

        const latitude = group.reduce((sum, point) => sum + point.latitude, 0) / group.length;
        const longitude = group.reduce((sum, point) => sum + point.longitude, 0) / group.length;
        const icon = clusterIcon(kind, group.length);
        const marker = new maps.Marker({
          position: new maps.LatLng(latitude, longitude),
          map,
          title: kind === "building" ? `건물 내 ${group.length}곳` : `영역 내 ${group.length}곳`,
          icon: {
            content: icon.content,
            size: new maps.Size(icon.style.size, icon.style.size),
            anchor: new maps.Point(icon.style.size / 2, icon.style.size / 2),
          },
        });
        if (kind === "building") {
          maps.Event.addListener(marker, "click", () => {
            select(buildingKeyOf(group[0]), null);
          });
        } else {
          maps.Event.addListener(marker, "click", () => {
            select(null, null);
            map.morph(new maps.LatLng(latitude, longitude), Math.min(zoom + 1, 18));
          });
        }
        return marker;
      });

      setPoints(next);
      setClusterCount(null);
      if (focusFirst && next[0]) {
        map.setCenter(new maps.LatLng(next[0].latitude, next[0].longitude));
        map.setZoom(SEARCH_FOCUS_ZOOM);
      }
    },
    [select],
  );

  const renderClusters = useCallback(
    (clusters: MapCluster[]) => {
      const maps = mapsRef.current;
      const map = mapRef.current;
      if (!maps || !map) return;

      markersRef.current.forEach((marker) => marker.setMap(null));
      markersRef.current = [];
      pointsRef.current = [];

      const zoom = map.getZoom();
      markersRef.current = clusters
        .filter((cluster) => cluster.latitude != null && cluster.longitude != null)
        .map((cluster) => {
          const icon = clusterIcon("area", cluster.count);
          const marker = new maps.Marker({
            position: new maps.LatLng(cluster.latitude as number, cluster.longitude as number),
            map,
            title: `${cluster.regionName} ${formatNumber(cluster.count)}곳`,
            icon: {
              content: icon.content,
              size: new maps.Size(icon.style.size, icon.style.size),
              anchor: new maps.Point(icon.style.size / 2, icon.style.size / 2),
            },
          });
          maps.Event.addListener(marker, "click", () => {
            select(null, null);
            map.morph(new maps.LatLng(cluster.latitude as number, cluster.longitude as number), Math.min(zoom + 2, 18));
          });
          return marker;
        });

      setPoints([]);
      setClusterCount(clusters.length);
    },
    [select],
  );

  const loadViewport = useCallback(async () => {
    const map = mapRef.current;
    if (!map) return;
    const seq = ++viewportSeqRef.current;
    searchSeqRef.current++;
    const bounds = map.getBounds();
    const sw = bounds.getMin();
    const ne = bounds.getMax();
    try {
      const zoom = map.getZoom();
      if (zoom <= AREA_CLUSTER_MAX_ZOOM) {
        const clusters = await apiGet<MapCluster[]>(
          `/companies/map/clusters?swLat=${sw.lat()}&swLng=${sw.lng()}&neLat=${ne.lat()}&neLng=${ne.lng()}&zoom=${zoom}`,
        );
        if (seq !== viewportSeqRef.current || appliedRef.current.q) return;
        setViewportLimited(false);
        renderClusters(Array.isArray(clusters) ? clusters : []);
        setStatus("");
        return;
      }
      const data = await apiGet<MapPoint[]>(
        `/companies/map?swLat=${sw.lat()}&swLng=${sw.lng()}&neLat=${ne.lat()}&neLng=${ne.lng()}&limit=${MAP_POINT_LIMIT}`,
      );
      if (seq !== viewportSeqRef.current || appliedRef.current.q) return;
      const rows = Array.isArray(data) ? data : [];
      setViewportLimited(rows.length >= MAP_POINT_LIMIT);
      renderPoints(rows, false);
      setStatus("");
    } catch {
      if (seq !== viewportSeqRef.current) return;
      setStatus("지도 데이터를 불러오지 못했습니다.");
    }
  }, [renderClusters, renderPoints]);

  const loadSearch = useCallback(
    async (keyword: string, searchType: SearchType) => {
      const seq = ++searchSeqRef.current;
      viewportSeqRef.current++;
      try {
        const data = await apiGet<MapPoint[]>(
          `/companies/map/search?q=${encodeURIComponent(keyword)}&type=${searchType}&limit=${MAP_POINT_LIMIT}`,
        );
        if (seq !== searchSeqRef.current) return;
        setViewportLimited(false);
        renderPoints(Array.isArray(data) ? data : [], true);
        setStatus("");
      } catch {
        if (seq !== searchSeqRef.current) return;
        setStatus("검색 결과를 불러오지 못했습니다.");
      }
    },
    [renderPoints],
  );

  useEffect(() => {
    if (configLoading || !clientId || !containerRef.current) return;
    let alive = true;

    (async () => {
      try {
        await loadNaverMaps(clientId);
      } catch {
        if (alive) setStatus("네이버 지도 SDK를 불러오지 못했습니다.");
        return;
      }
      if (!alive || !containerRef.current || !window.naver) return;

      const { maps } = window.naver;
      const map = new maps.Map(containerRef.current, {
        center: new maps.LatLng(initialHash.lat ?? DEFAULT_CENTER.lat, initialHash.lng ?? DEFAULT_CENTER.lng),
        zoom: initialHash.z ?? DEFAULT_ZOOM,
        minZoom: 5,
      });
      mapRef.current = map;
      mapsRef.current = maps;
      setMapReady(true);

      maps.Event.addListener(map, "idle", () => {
        updateHash(selectedBuildingRef.current, selectedCompanyIdRef.current);
        if (appliedRef.current.q) {
          renderPoints(pointsRef.current, false);
        } else {
          void loadViewport();
        }
      });
    })();

    return () => {
      alive = false;
      markersRef.current.forEach((marker) => marker.setMap(null));
      markersRef.current = [];
      pointsRef.current = [];
      mapRef.current = null;
      mapsRef.current = null;
      setMapReady(false);
    };
  }, [clientId, configLoading, initialHash, loadViewport, renderPoints, updateHash]);

  useEffect(() => {
    if (!mapReady) return;
    if (applied.q) {
      void loadSearch(applied.q, applied.type);
    } else {
      void loadViewport();
    }
  }, [mapReady, applied, loadSearch, loadViewport]);

  useEffect(() => {
    if (points.length === 0) return;
    if (selectedBuilding && !points.some((point) => buildingKeyOf(point) === selectedBuilding)) {
      select(null, null);
    }
  }, [points, selectedBuilding, select]);

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const keyword = q.trim();
    const next: AppliedSearch = { q: keyword, type };
    setApplied(next);
    selectedBuildingRef.current = null;
    selectedCompanyIdRef.current = null;
    setSelectedBuilding(null);
    setSelectedCompanyId(null);
    const params = new URLSearchParams();
    if (keyword) {
      params.set("q", keyword);
      params.set("type", type);
    }
    const suffix = params.toString();
    const hash = buildHash(null, null);
    window.history.replaceState(null, "", `/company/map${suffix ? `?${suffix}` : ""}${hash}`);
  };

  const onClear = () => {
    setQ("");
    setApplied({ q: "", type });
    selectedBuildingRef.current = null;
    selectedCompanyIdRef.current = null;
    setSelectedBuilding(null);
    setSelectedCompanyId(null);
    const hash = buildHash(null, null);
    window.history.replaceState(null, "", `/company/map${hash}`);
  };

  const focusPoint = (point: MapPoint) => {
    const maps = mapsRef.current;
    const map = mapRef.current;
    if (!maps || !map) return;
    select(buildingKeyOf(point), point.companyId);
    map.setCenter(new maps.LatLng(point.latitude, point.longitude));
    if (map.getZoom() < SEARCH_FOCUS_ZOOM) map.setZoom(SEARCH_FOCUS_ZOOM);
  };

  const scopedPoints = selectedBuilding
    ? points.filter((point) => buildingKeyOf(point) === selectedBuilding)
    : points;
  const dedupedPoints = [...new Map(scopedPoints.map((point) => [point.companyId, point])).values()];
  const sortedPoints = [...dedupedPoints].sort(
    (a, b) =>
      Number(b.companyStatus === "ACTIVE") - Number(a.companyStatus === "ACTIVE") ||
      a.displayName.localeCompare(b.displayName, "ko"),
  );
  const activeCount = dedupedPoints.filter((point) => point.companyStatus === "ACTIVE").length;
  const selectedBuildingAddress = selectedBuilding
    ? (points.find((point) => buildingKeyOf(point) === selectedBuilding)?.addressText ?? null)
    : null;

  return (
    <div className="mx-auto max-w-6xl px-6 py-8">
      <div className="flex items-baseline justify-between">
        <h1 className="text-2xl font-bold text-slate-900">지도</h1>
        <span className="text-sm text-slate-500">{clientId ? (clusterCount != null ? `${clusterCount}개 지역` : `${points.length}개 표시`) : ""}</span>
      </div>
      <p className="mt-2 text-sm text-slate-600">
        회사명·사업자번호·주소·업종으로 검색하거나 현재 지도 영역의 회사를 확인할 수 있습니다. 인접 마커는
        클러스터로 묶여 표시되며, 마커를 선택하면 검색 아래 법인 목록에서 상세를 확인할 수 있습니다.
      </p>

      <div className="mt-4 flex flex-col gap-4 lg:flex-row">
        <aside className="w-full lg:w-80 lg:shrink-0">
          <form onSubmit={onSubmit} className="rounded-lg border border-slate-200 bg-white p-3">
            <input
              value={q}
              onChange={(event) => setQ(event.target.value)}
              placeholder="회사명 · 사업자번호 · 주소 · 업종"
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm outline-none focus:border-slate-500"
            />
            <div className="mt-2 flex gap-2">
              <select
                value={type}
                onChange={(event) => setType(event.target.value as SearchType)}
                className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-2 py-2 text-xs outline-none focus:border-slate-500"
              >
                {SEARCH_TYPES.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
              <button
                type="submit"
                className="shrink-0 rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white hover:bg-slate-700"
              >
                검색
              </button>
            </div>
          </form>

          <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
            <span>
              {applied.q
                ? `"${applied.q}" 검색 결과`
                : `현재 지도 영역 · 최대 ${MAP_POINT_LIMIT.toLocaleString()}건`}
            </span>
            <span>{points.length}개 표시</span>
          </div>

          {!applied.q && viewportLimited ? (
            <div className="mt-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-[11px] text-amber-800">
              표시 상한 {MAP_POINT_LIMIT.toLocaleString()}건에 도달했습니다. 지도를 확대하면 해당 영역의 회사를 더 정확히 볼 수
              있습니다.
            </div>
          ) : null}

          {selectedBuilding ? (
            <div className="mt-2 rounded-lg border border-teal-200 bg-teal-50 px-3 py-2 text-xs text-teal-900">
              <div className="flex items-start justify-between gap-2">
                <div className="min-w-0">
                  <div className="font-medium">선택한 건물</div>
                  <div className="truncate text-teal-700">{selectedBuildingAddress || "주소 정보 없음"}</div>
                </div>
                <button
                  type="button"
                  onClick={() => select(null, null)}
                  className="shrink-0 text-teal-700 underline-offset-2 hover:underline"
                >
                  해제
                </button>
              </div>
            </div>
          ) : null}

          <div className="mt-3 flex items-baseline justify-between gap-2">
            <h2 className="text-sm font-semibold text-slate-900">영업 중 법인 {activeCount}곳</h2>
            <span className="text-xs text-slate-500">전체 {dedupedPoints.length}곳</span>
          </div>

          <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-[11px] text-slate-500">
            <span className="inline-flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-full bg-slate-500" />
              영역 2~9
            </span>
            <span className="inline-flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-full bg-blue-600" />
              10~49
            </span>
            <span className="inline-flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-full bg-amber-600" />
              50~199
            </span>
            <span className="inline-flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-full bg-red-600" />
              200+
            </span>
            <span className="inline-flex items-center gap-1">
              <span className="inline-block h-2.5 w-2.5 rounded-sm bg-teal-600" />
              건물
            </span>
          </div>

          <ul className="mt-2 max-h-[52vh] divide-y divide-slate-200 overflow-auto rounded-lg border border-slate-200 bg-white">
            {sortedPoints.map((point) => (
              <li
                key={point.companyId}
                className={`flex items-start gap-2 px-3 py-2 ${
                  selectedCompanyId === point.companyId ? "bg-slate-100" : ""
                }`}
              >
                <button type="button" onClick={() => focusPoint(point)} className="min-w-0 flex-1 text-left">
                  <div className="flex items-center gap-1.5">
                    <span className="truncate text-sm font-medium text-slate-900">{point.displayName}</span>
                    <span
                      className={`shrink-0 rounded px-1.5 py-0.5 text-[10px] font-medium ${
                        point.companyStatus === "ACTIVE"
                          ? "bg-emerald-50 text-emerald-700"
                          : "bg-slate-100 text-slate-600"
                      }`}
                    >
                      {statusLabel(point.companyStatus)}
                    </span>
                  </div>
                  <div className="mt-0.5 flex flex-wrap items-center gap-x-2 text-xs text-slate-500">
                    <span className="truncate">{point.industryName || "업종 정보 없음"}</span>
                    <span className="shrink-0">
                      {point.employeeCount == null
                        ? "인원 정보 없음"
                        : `인원 ${formatNumber(point.employeeCount)}명`}
                    </span>
                  </div>
                  <div className="mt-0.5 truncate text-[11px] text-slate-400">
                    {point.addressText || "주소 없음"}
                  </div>
                </button>
                <a
                  href={`/company/companies/${point.companyId}`}
                  className="shrink-0 text-xs text-slate-500 underline-offset-2 hover:text-slate-900 hover:underline"
                >
                  상세
                </a>
              </li>
            ))}
            {sortedPoints.length === 0 ? (
              <li className="px-3 py-6 text-sm text-slate-500">
                {selectedBuilding
                  ? "선택한 건물에 표시할 법인이 없습니다."
                  : applied.q
                    ? "좌표가 있는 검색 결과가 없습니다."
                    : "현재 지도 영역에 표시할 회사가 없습니다."}
              </li>
            ) : null}
          </ul>

          {applied.q ? (
            <button type="button" onClick={onClear} className="mt-2 text-xs text-slate-500 hover:text-slate-900">
              검색 초기화
            </button>
          ) : null}
        </aside>

        <div className="min-w-0 flex-1">
          {status ? <div className="mb-2 text-sm text-red-600">{status}</div> : null}
          {!configLoading && !clientId && !status ? (
            <div className="mb-2 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
              NAVER_MAP_CLIENT_ID가 설정되지 않아 지도를 표시할 수 없습니다.
            </div>
          ) : null}
          <div ref={containerRef} className="h-[70vh] w-full rounded-lg border border-slate-200 bg-white" />
        </div>
      </div>
    </div>
  );
}
