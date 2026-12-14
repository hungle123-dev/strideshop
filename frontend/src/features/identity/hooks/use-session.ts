'use client';

import { useSyncExternalStore } from 'react';
import {
  sessionState,
  subscribeSession,
  UNKNOWN_SESSION,
  type SessionState,
} from '@/shared/lib/session';

/** Ai đang đăng nhập. Lúc render ở server và lúc trang vừa mở luôn là `unknown`. */
export function useSession(): SessionState {
  return useSyncExternalStore(subscribeSession, sessionState, () => UNKNOWN_SESSION);
}
