'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cartApi, cartKeys } from '../api/cart.client';
import { cartErrorMessage } from '../lib/cart-errors';
import type { Cart } from '../lib/types';

/**
 * Giỏ hàng phía client (CART-02, docs/07 §3). Hai mục cache:
 * - `cartKeys.count`: số trên mini-cart, có ở mọi trang.
 * - `cartKeys.cart`: cả giỏ, chỉ trang giỏ dùng.
 * Mọi mutation trả về giỏ mới nhất, nên sau khi thành công ghi thẳng vào hai mục này thay vì gọi lại.
 */
export function useCartCount() {
  return useQuery({ queryKey: cartKeys.count, queryFn: cartApi.count });
}

export function useCart() {
  return useQuery({ queryKey: cartKeys.cart, queryFn: cartApi.get });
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
 * 2. `onError`: API từ chối (vượt giới hạn, SKU bị gỡ, mất mạng) → trả mini-cart về số đã nhớ và
 *    báo lỗi.
 * 3. `onSuccess`: lấy giỏ server trả về làm sự thật (số có thể khác số đoán, ví dụ tab khác vừa
 *    thêm), báo thành công.
 */
export function useAddToCart() {
  const queryClient = useQueryClient();
  const router = useRouter();
  const storeCart = useStoreCart();

  return useMutation({
    mutationFn: ({ skuId, quantity = 1 }: { skuId: string; quantity?: number }) =>
      cartApi.add(skuId, quantity),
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
      toast.success(t.cart.added, {
        action: { label: t.cart.viewCart, onClick: () => router.push(routes.cart) },
      });
    },
  });
}

/** Đổi số lượng (`quantity`) hoặc xóa dòng (`null`) ở trang giỏ: chờ server, không optimistic. */
export function useUpdateCartLine() {
  const queryClient = useQueryClient();
  const storeCart = useStoreCart();

  return useMutation({
    mutationFn: ({ skuId, quantity }: { skuId: string; quantity: number | null }) =>
      quantity === null ? cartApi.remove(skuId) : cartApi.change(skuId, quantity),
    onSuccess: storeCart,
    onError: (error) => {
      toast.error(cartErrorMessage(error));
      // giỏ trên màn hình có thể đã cũ (tab khác vừa sửa): tải lại
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
    },
  });
}
