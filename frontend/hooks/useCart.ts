'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { ApiError, apiData } from '@/lib/api/client';
import type { Cart, CartCount } from '@/lib/api/types';

/**
 * Giỏ hàng phía client (CART-02, docs/07 §3). Giỏ là riêng của từng người (cookie `cart_id`
 * HttpOnly) nên luôn gọi qua `/api/v1` cùng domain, không cache ở server.
 *
 * Hai mục cache của TanStack Query:
 * - `['cart', 'count']`: số trên mini-cart, có ở mọi trang.
 * - `['cart']`: cả giỏ, chỉ trang /cart dùng.
 * Mọi mutation trả về giỏ mới nhất, nên sau khi thành công ghi thẳng vào hai mục này thay vì gọi lại.
 */
export const cartKeys = {
  cart: ['cart'] as const,
  count: ['cart', 'count'] as const,
};

const json = (body: unknown) => ({ body: JSON.stringify(body) });

export function useCartCount() {
  return useQuery({
    queryKey: cartKeys.count,
    queryFn: async () => (await apiData<CartCount>('/cart/count', { cache: 'no-store' })).count,
  });
}

export function useCart() {
  return useQuery({
    queryKey: cartKeys.cart,
    queryFn: () => apiData<Cart>('/cart', { cache: 'no-store' }),
  });
}

/** Thông báo dễ hiểu theo `code` lỗi của API (docs/06 §3). */
export function cartErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case 'CART_LINE_LIMIT_EXCEEDED':
        return 'Mỗi sản phẩm chỉ mua tối đa 5 cái.';
      case 'SKU_NOT_FOUND':
        return 'Sản phẩm này không còn bán.';
      case 'CART_ITEM_NOT_FOUND':
        return 'Sản phẩm không còn trong giỏ, đã tải lại giỏ.';
    }
  }
  return 'Không cập nhật được giỏ hàng, vui lòng thử lại.';
}

/** Sau mutation thành công: giỏ server trả về là sự thật, ghi đè cả hai mục cache. */
function useStoreCart() {
  const queryClient = useQueryClient();
  return (cart: Cart) => {
    queryClient.setQueryData(cartKeys.cart, cart);
    queryClient.setQueryData(cartKeys.count, cart.totalQuantity);
  };
}

/**
 * "Thêm vào giỏ" với optimistic update (docs/07 §3):
 *
 * 1. `onMutate` (trước khi gọi API): dừng mọi lần tải số đếm đang chạy để nó không ghi đè số mới,
 *    nhớ số cũ, rồi cộng ngay `quantity` vào mini-cart — khách thấy phản hồi tức thì (OBS-02).
 * 2. `onError`: API từ chối (vượt 5, SKU bị gỡ, mất mạng) → trả mini-cart về số đã nhớ và báo lỗi.
 * 3. `onSuccess`: lấy giỏ server trả về làm sự thật (số có thể khác số đoán, ví dụ tab khác vừa
 *    thêm), báo thành công.
 */
export function useAddToCart() {
  const queryClient = useQueryClient();
  const router = useRouter();
  const storeCart = useStoreCart();

  return useMutation({
    mutationFn: ({ skuId, quantity = 1 }: { skuId: string; quantity?: number }) =>
      apiData<Cart>('/cart/items', { method: 'POST', ...json({ skuId, quantity }) }),
    onMutate: async ({ quantity = 1 }) => {
      await queryClient.cancelQueries({ queryKey: cartKeys.count });
      const previous = queryClient.getQueryData<number>(cartKeys.count);
      queryClient.setQueryData<number>(cartKeys.count, (n) => (n ?? 0) + quantity);
      return { previous };
    },
    onError: (error, _variables, context) => {
      queryClient.setQueryData(cartKeys.count, context?.previous);
      toast.error(cartErrorMessage(error));
    },
    onSuccess: (cart) => {
      storeCart(cart);
      toast.success('Đã thêm vào giỏ hàng', {
        action: { label: 'Xem giỏ', onClick: () => router.push('/cart') },
      });
    },
  });
}

/** Đổi số lượng hoặc xóa dòng ở trang /cart: chờ server rồi mới cập nhật (không optimistic). */
export function useUpdateCartLine() {
  const queryClient = useQueryClient();
  const storeCart = useStoreCart();

  return useMutation({
    mutationFn: ({ skuId, quantity }: { skuId: string; quantity: number | null }) =>
      quantity === null
        ? apiData<Cart>(`/cart/items/${skuId}`, { method: 'DELETE' })
        : apiData<Cart>(`/cart/items/${skuId}`, { method: 'PATCH', ...json({ quantity }) }),
    onSuccess: storeCart,
    onError: (error) => {
      toast.error(cartErrorMessage(error));
      // giỏ trên màn hình có thể đã cũ (tab khác vừa sửa): tải lại
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
    },
  });
}
