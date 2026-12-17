import { useAuth as useShellAuth, type AuthState, type UserProfile } from "@sh-platform/shell";

export type { AuthState, UserProfile };

/** company-insight 앱 인증 훅 — 공용 셸 useAuth 래퍼 */
export function useAuth(): AuthState {
  return useShellAuth("company");
}
