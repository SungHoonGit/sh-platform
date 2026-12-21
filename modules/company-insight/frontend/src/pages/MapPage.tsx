import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { apiGet } from "../api/client";

type MapPoint = { companyId: number; displayName: string; latitude: number; longitude: number; addressText?: string };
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
const CLUSTER_MAX_ZOOM = 15;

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

function readSearch(): AppliedSearch {
  const params = new URLSearchParams(window.location.search);
  const raw = (params.get("type") ?? "ALL").toUpperCase();
  const type = SEARCH_TYPE_VALUES.includes(raw as SearchType) ? (raw as SearchType) : "ALL";
  return { q: (params.get("q") ?? "").trim(), type };
}

function clusterIcon(count: number): string {
  return `<div style="cursor:pointer;display:flex;align-items:center;justify-content:center;width:40px;height:40px;border-radius:9999px;background:#0f172a;color:#fff;font-size:12px;font-weight:700;border:2px solid #fff;box-shadow:0 1px 4px rgba(0,0,0,0.3)">${count}</div>`;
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
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<NaverMapInstance | null>(null);
  const mapsRef = useRef<NaverMapsApi["maps"] | null>(null);
  const markersRef = useRef<NaverMarker[]>([]);
  const pointsRef = useRef<MapPoint[]>([]);
  const appliedRef = useRef<AppliedSearch>(readSearch());

  const [clientId, setClientId] = useState("");
  const [configLoading, setConfigLoading] = useState(true);
  const [mapReady, setMapReady] = useState(false);
  const [status, setStatus] = useState("");
  const [points, setPoints] = useState<MapPoint[]>([]);
  const [applied, setApplied] = useState<AppliedSearch>(() => readSearch());
  const [q, setQ] = useState(applied.q);
  const [type, setType] = useState<SearchType>(applied.type);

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

  const renderPoints = useCallback((next: MapPoint[], focusFirst: boolean) => {
    const maps = mapsRef.current;
    const map = mapRef.current;
    if (!maps || !map) return;

    markersRef.current.forEach((marker) => marker.setMap(null));
    markersRef.current = [];
    pointsRef.current = next;

    const zoom = map.getZoom();
    const groups = new Map<string, MapPoint[]>();
    next.forEach((point, index) => {
      let key = `p:${index}`;
      if (zoom <= CLUSTER_MAX_ZOOM) {
        const offset = map.getProjection().fromCoordToOffset(new maps.LatLng(point.latitude, point.longitude));
        key = `${Math.floor(offset.x / CLUSTER_GRID_SIZE)}:${Math.floor(offset.y / CLUSTER_GRID_SIZE)}`;
      }
      const group = groups.get(key);
      if (group) group.push(point);
      else groups.set(key, [point]);
    });

    markersRef.current = Array.from(groups.values()).map((group) => {
      if (group.length === 1) {
        const point = group[0];
        const marker = new maps.Marker({
          position: new maps.LatLng(point.latitude, point.longitude),
          map,
          title: point.displayName,
        });
        maps.Event.addListener(marker, "click", () => {
          window.location.href = `/company/companies/${point.companyId}`;
        });
        return marker;
      }

      const latitude = group.reduce((sum, point) => sum + point.latitude, 0) / group.length;
      const longitude = group.reduce((sum, point) => sum + point.longitude, 0) / group.length;
      const marker = new maps.Marker({
        position: new maps.LatLng(latitude, longitude),
        map,
        icon: {
          content: clusterIcon(group.length),
          size: new maps.Size(40, 40),
          anchor: new maps.Point(20, 20),
        },
      });
      maps.Event.addListener(marker, "click", () => {
        map.morph(new maps.LatLng(latitude, longitude), Math.min(zoom + 1, 18));
      });
      return marker;
    });

    setPoints(next);
    if (focusFirst && next[0]) {
      map.setCenter(new maps.LatLng(next[0].latitude, next[0].longitude));
      map.setZoom(14);
    }
  }, []);

  const loadViewport = useCallback(async () => {
    const map = mapRef.current;
    if (!map) return;
    const bounds = map.getBounds();
    const sw = bounds.getMin();
    const ne = bounds.getMax();
    try {
      const data = await apiGet<MapPoint[]>(
        `/companies/map?swLat=${sw.lat()}&swLng=${sw.lng()}&neLat=${ne.lat()}&neLng=${ne.lng()}&limit=${MAP_POINT_LIMIT}`,
      );
      renderPoints(Array.isArray(data) ? data : [], false);
      setStatus("");
    } catch {
      setStatus("지도 데이터를 불러오지 못했습니다.");
    }
  }, [renderPoints]);

  const loadSearch = useCallback(
    async (keyword: string, searchType: SearchType) => {
      try {
        const data = await apiGet<MapPoint[]>(
          `/companies/map/search?q=${encodeURIComponent(keyword)}&type=${searchType}&limit=${MAP_POINT_LIMIT}`,
        );
        renderPoints(Array.isArray(data) ? data : [], true);
        setStatus("");
      } catch {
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
        center: new maps.LatLng(37.5665, 126.978),
        zoom: 7,
        minZoom: 5,
      });
      mapRef.current = map;
      mapsRef.current = maps;
      setMapReady(true);

      maps.Event.addListener(map, "idle", () => {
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
  }, [clientId, configLoading, loadViewport, renderPoints]);

  useEffect(() => {
    if (!mapReady) return;
    if (applied.q) {
      void loadSearch(applied.q, applied.type);
    } else {
      void loadViewport();
    }
  }, [mapReady, applied, loadSearch, loadViewport]);

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const keyword = q.trim();
    const next: AppliedSearch = { q: keyword, type };
    setApplied(next);
    const params = new URLSearchParams();
    if (keyword) {
      params.set("q", keyword);
      params.set("type", type);
    }
    const suffix = params.toString();
    window.history.replaceState(null, "", `/company/map${suffix ? `?${suffix}` : ""}`);
  };

  const onClear = () => {
    setQ("");
    setApplied({ q: "", type });
    window.history.replaceState(null, "", "/company/map");
  };

  const focusPoint = (point: MapPoint) => {
    const maps = mapsRef.current;
    const map = mapRef.current;
    if (!maps || !map) return;
    map.setCenter(new maps.LatLng(point.latitude, point.longitude));
    map.setZoom(15);
  };

  return (
    <div className="mx-auto max-w-6xl px-6 py-8">
      <div className="flex items-baseline justify-between">
        <h1 className="text-2xl font-bold text-slate-900">지도</h1>
        <span className="text-sm text-slate-500">{clientId ? `${points.length}개 표시` : ""}</span>
      </div>
      <p className="mt-2 text-sm text-slate-600">
        회사명·사업자번호·주소·업종으로 검색하거나 현재 지도 영역의 회사를 확인할 수 있습니다. 인접 마커는
        클러스터로 묶여 표시되며, 확대하면 개별 마커로 표시됩니다.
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
            <span>{applied.q ? `"${applied.q}" 검색 결과` : "현재 지도 영역"}</span>
            <span>{points.length}개</span>
          </div>

          <ul className="mt-2 max-h-[52vh] divide-y divide-slate-200 overflow-auto rounded-lg border border-slate-200 bg-white">
            {points.map((point) => (
              <li key={`${point.companyId}-${point.latitude}-${point.longitude}`} className="flex items-start gap-2 px-3 py-2">
                <button type="button" onClick={() => focusPoint(point)} className="min-w-0 flex-1 text-left">
                  <div className="truncate text-sm font-medium text-slate-900">{point.displayName}</div>
                  <div className="truncate text-xs text-slate-500">{point.addressText || "주소 없음"}</div>
                </button>
                <a
                  href={`/company/companies/${point.companyId}`}
                  className="shrink-0 text-xs text-slate-500 underline-offset-2 hover:text-slate-900 hover:underline"
                >
                  상세
                </a>
              </li>
            ))}
            {points.length === 0 ? (
              <li className="px-3 py-6 text-sm text-slate-500">
                {applied.q ? "좌표가 있는 검색 결과가 없습니다." : "현재 지도 영역에 표시할 회사가 없습니다."}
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
