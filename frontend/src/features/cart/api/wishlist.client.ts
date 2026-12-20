import { apiData, apiFetch } from '@/shared/lib/api-client';
import type { Schemas } from '@/shared/lib/api-types';

export async function readWishlist(signal: AbortSignal) {
  const result = await apiData<Schemas['WishlistResponse']>('/me/wishlist', {
    cache: 'no-store',
    signal,
  });
  return result.colorwayCodes;
}

export function saveFavourite(code: string, saved: boolean) {
  return apiFetch<void>(`/me/wishlist/${encodeURIComponent(code)}`, {
    method: saved ? 'PUT' : 'DELETE',
    signal: AbortSignal.timeout(10000),
  });
}
