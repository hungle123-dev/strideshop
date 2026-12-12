'use client';

import { useSyncExternalStore } from 'react';
import {
  NO_SHORT_LINES,
  shortLinesSnapshot,
  subscribeShortLines,
  type ShortLine,
} from '../lib/short-lines';

/** Dòng đang bị đánh dấu thiếu hàng (WEB-10); server render luôn là rỗng. */
export function useShortLines(): ShortLine[] {
  return useSyncExternalStore(subscribeShortLines, shortLinesSnapshot, () => NO_SHORT_LINES);
}
