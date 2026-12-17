import { useEffect, useRef, useState } from "react";
import { apiGet } from "../api/client";

type MapPoint = { companyId: number; displayName: string; latitude: number; longitude: number; addressText?: string };

interface NaverLatLng {
  lat(): number;
  lng(): number;
}
interface NaverBounds {
  getMin(): NaverLatLng;
  getMax(): NaverLatLng;
}
interface NaverMapInstance {
  getBounds(): NaverBounds;
}
interface NaverMarker {
  setMap(map: unknown | null): void;
}
interface NaverMapsApi {
  maps: {
    Map: new (el: HTMLElement, opts: Record<string, unknown>) => NaverMapInstance;
    LatLng: new (lat: number, lng: number) => unknown;
    Marker: new (opts: { position: unknown; map: unknown; title?: string }) => NaverMarker;
    Event: { addListener(target: unknown, event: string, listener: () => void): void };
  };
}

declare global {
  interface Window {
    naver?: NaverMapsApi;
  }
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
  const [clientId, setClientId] = useState("");
  const [configLoading, setConfigLoading] = useState(true);
  const [status, setStatus] = useState("");
  const [count, setCount] = useState(0);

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

  useEffect(() => {
    if (configLoading || !clientId || !containerRef.current) return;
    let alive = true;
    let requestSeq = 0;
    let markers: NaverMarker[] = [];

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

      const loadPoints = async () => {
        const seq = ++requestSeq;
        const bounds = map.getBounds();
        const sw = bounds.getMin();
        const ne = bounds.getMax();
        try {
          const points = await apiGet<MapPoint[]>(
            `/companies/map?swLat=${sw.lat()}&swLng=${sw.lng()}&neLat=${ne.lat()}&neLng=${ne.lng()}&limit=200`,
          );
          if (!alive || seq !== requestSeq) return;
          markers.forEach((m) => m.setMap(null));
          markers = points.map((p) => {
            const marker = new maps.Marker({
              position: new maps.LatLng(p.latitude, p.longitude),
              map,
              title: p.displayName,
            });
            maps.Event.addListener(marker, "click", () => {
              window.location.href = `/company/companies/${p.companyId}`;
            });
            return marker;
          });
          setCount(points.length);
          setStatus("");
        } catch {
          if (alive && seq === requestSeq) setStatus("지도 데이터를 불러오지 못했습니다.");
        }
      };

      maps.Event.addListener(map, "idle", () => {
        void loadPoints();
      });
      void loadPoints();
    })();

    return () => {
      alive = false;
      markers.forEach((m) => m.setMap(null));
      markers = [];
    };
  }, [clientId, configLoading]);

  return (
    <div className="mx-auto max-w-6xl px-6 py-8">
      <div className="flex items-baseline justify-between">
        <h1 className="text-2xl font-bold text-slate-900">지도</h1>
        <span className="text-sm text-slate-500">{clientId ? `${count}개 표시` : ""}</span>
      </div>
      <p className="mt-2 text-sm text-slate-600">
        현재 지도 영역에 좌표가 있는 회사를 표시합니다. (주소 지오코딩/적재 후 마커가 표시됩니다)
      </p>
      {status ? <div className="mt-3 text-sm text-red-600">{status}</div> : null}
      {!configLoading && !clientId && !status ? (
        <div className="mt-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
          NAVER_MAP_CLIENT_ID가 설정되지 않아 지도를 표시할 수 없습니다.
        </div>
      ) : null}
      <div ref={containerRef} className="mt-4 h-[70vh] w-full rounded-lg border border-slate-200 bg-white" />
    </div>
  );
}
