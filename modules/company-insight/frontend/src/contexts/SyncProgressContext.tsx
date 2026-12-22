import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { X } from "lucide-react";
import type { GlobalHeaderProps } from "@sh-platform/shell";
import { apiGet, apiPost } from "../api/client";

export type BatchStatus = {
  running: boolean;
  currentSource?: string | null;
  currentLabel?: string | null;
  completedSteps: number;
  totalSteps: number;
  startedAt?: string | null;
  endedAt?: string | null;
  message?: string | null;
  processed?: number;
  total?: number;
  unit?: string | null;
  detail?: string | null;
};

type SyncProgressContextValue = {
  status: BatchStatus | null;
  completedMessage: string | null;
  panelOpen: boolean;
  setPanelOpen: (open: boolean) => void;
  refresh: () => Promise<BatchStatus | null>;
  startBatch: () => Promise<BatchStatus>;
  startProfileBackfill: () => Promise<BatchStatus>;
  startFullRefresh: () => Promise<BatchStatus>;
};

const SyncProgressContext = createContext<SyncProgressContextValue | null>(null);

export function SyncProgressProvider({ enabled, children }: { enabled: boolean; children: ReactNode }) {
  const [status, setStatus] = useState<BatchStatus | null>(null);
  const [completedMessage, setCompletedMessage] = useState<string | null>(null);
  const [panelOpen, setPanelOpen] = useState(false);
  const wasRunning = useRef(false);
  const hideTimer = useRef<number | null>(null);

  const applyStatus = useCallback((res: BatchStatus) => {
    setStatus(res);
    if (res.running) {
      wasRunning.current = true;
      setCompletedMessage(null);
      if (hideTimer.current != null) {
        window.clearTimeout(hideTimer.current);
        hideTimer.current = null;
      }
    } else if (wasRunning.current) {
      wasRunning.current = false;
      setCompletedMessage(res.message || "동기화 완료");
      if (hideTimer.current != null) window.clearTimeout(hideTimer.current);
      hideTimer.current = window.setTimeout(() => setCompletedMessage(null), 30000);
    }
  }, []);

  const refresh = useCallback(async () => {
    if (!enabled) return null;
    try {
      const res = await apiGet<BatchStatus>("/admin/sync/batch");
      applyStatus(res);
      return res;
    } catch {
      return null;
    }
  }, [enabled, applyStatus]);

  useEffect(() => {
    if (!enabled) return;
    void refresh();
    const interval = window.setInterval(() => {
      void refresh();
    }, status?.running ? 2000 : 5000);
    return () => window.clearInterval(interval);
  }, [enabled, status?.running, refresh]);

  useEffect(() => {
    return () => {
      if (hideTimer.current != null) window.clearTimeout(hideTimer.current);
    };
  }, []);

  const startBatch = useCallback(async () => {
    const res = await apiPost<BatchStatus>("/admin/sync/batch", {});
    applyStatus(res);
    return res;
  }, [applyStatus]);

  const startProfileBackfill = useCallback(async () => {
    const res = await apiPost<BatchStatus>("/admin/sync/batch/profile-backfill", {});
    applyStatus(res);
    return res;
  }, [applyStatus]);

  const startFullRefresh = useCallback(async () => {
    const res = await apiPost<BatchStatus>("/admin/sync/batch/full-refresh", {});
    applyStatus(res);
    return res;
  }, [applyStatus]);

  return (
    <SyncProgressContext.Provider
      value={{ status, completedMessage, panelOpen, setPanelOpen, refresh, startBatch, startProfileBackfill, startFullRefresh }}
    >
      {children}
    </SyncProgressContext.Provider>
  );
}

export function useSyncProgress() {
  const ctx = useContext(SyncProgressContext);
  if (!ctx) throw new Error("useSyncProgress must be used within SyncProgressProvider");
  return ctx;
}

export function progressPercent(status: BatchStatus | null | undefined): number {
  if (!status || status.totalSteps <= 0) return 0;
  const stepFraction =
    status.total && status.total > 0
      ? Math.min(1, Math.max(0, (status.processed ?? 0) / status.total))
      : 0;
  return Math.min(100, Math.round(((status.completedSteps + stepFraction) / status.totalSteps) * 100));
}

export function useSyncNotifications(): NonNullable<GlobalHeaderProps["notifications"]> {
  const { status, completedMessage, panelOpen, setPanelOpen } = useSyncProgress();
  const active = Boolean(status?.running);
  const percent = progressPercent(status);
  const processed = status?.processed ?? 0;
  const total = status?.total ?? 0;
  const unit = status?.unit || "건";

  return {
    count: active ? 1 : 0,
    done: completedMessage != null,
    panelOpen,
    onToggle: () => setPanelOpen(!panelOpen),
    panel: (
      <div className="absolute right-0 top-full mt-2 w-80 bg-white rounded-xl shadow-2xl border border-slate-200 z-50 overflow-hidden">
        <div className="bg-slate-800 text-white px-4 py-2.5 flex items-center justify-between">
          <span className="text-sm font-medium">동기화 현황</span>
          <button onClick={() => setPanelOpen(false)} className="text-slate-400 hover:text-white">
            <X size={14} />
          </button>
        </div>
        <div className="px-4 py-3">
          {active && status ? (
            <>
              <div className="flex items-center gap-2">
                <div className="w-2 h-2 rounded-full bg-blue-500 animate-pulse" />
                <span className="text-xs font-medium text-slate-700">
                  {status.currentLabel ?? "준비 중"} ({status.completedSteps}/{status.totalSteps})
                </span>
              </div>
              <div className="mt-2 h-2 overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full rounded-full bg-blue-500 transition-all"
                  style={{ width: `${percent}%` }}
                />
              </div>
              <div className="mt-2 flex items-center justify-between text-[11px] text-slate-500">
                <span>
                  {total > 0
                    ? `${processed.toLocaleString()} / ${total.toLocaleString()} ${unit}`
                    : `${processed.toLocaleString()} ${unit}`}
                </span>
                <span>{percent}%</span>
              </div>
              {status.detail ? (
                <div className="mt-1 truncate text-[10px] text-slate-400" title={status.detail}>
                  {status.detail}
                </div>
              ) : null}
            </>
          ) : completedMessage ? (
            <div className="flex items-center gap-2">
              <div className="w-2 h-2 rounded-full bg-green-500" />
              <span className="text-xs text-green-700">{completedMessage}</span>
            </div>
          ) : (
            <div className="text-center text-xs text-slate-400">진행 중인 동기화가 없습니다</div>
          )}
        </div>
      </div>
    ),
  };
}
