import { apiData } from '@/shared/lib/api-client';
import type { Cart, CartCount } from '../lib/types';

/**
 * Gọi Cart API (docs/06 §4.2). Giỏ là riêng của từng khách (cookie `cart_id` HttpOnly) nên luôn
 * gọi từ trình duyệt qua `/api/v1` cùng domain, không cache.
 */
const json = (body: unknown): RequestInit => ({ body: JSON.stringify(body) });

export const cartApi = {
  get: () => apiData<Cart>('/cart', { cache: 'no-store' }),
  count: async () => (await apiData<CartCount>('/cart/count', { cache: 'no-store' })).count,
  add: (skuId: string, quantity: number) =>
    apiData<Cart>('/cart/items', { method: 'POST', ...json({ skuId, quantity }) }),
  change: (skuId: string, quantity: number) =>
    apiData<Cart>(`/cart/items/${skuId}`, { method: 'PATCH', ...json({ quantity }) }),
  remove: (skuId: string) => apiData<Cart>(`/cart/items/${skuId}`, { method: 'DELETE' }),
};

/** Khóa cache TanStack Query: `count` cho mini-cart, `cart` cho trang giỏ. */
export const cartKeys = {
  cart: ['cart'] as const,
  count: ['cart', 'count'] as const,
};
