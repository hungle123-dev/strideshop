'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cartApi, cartKeys } from '../api/cart.client';
import { cartErrorMessage } from '../lib/cart-errors';
import { markCartChanged, mayHaveChangedCart } from '../lib/cart-revision';
import type { Cart } from '../lib/types';

/**
 * Giỏ hàng phía client (CART-02, docs/07 §3). Hai mục cache:
 * - `cartKeys.count`: số trên mini-cart, có ở mọi trang.
 * - `cartKeys.cart`: cả giỏ, chỉ trang giỏ dùng.
 * Mọi mutation trả về giỏ mới nhất, nên sau khi thành công ghi thẳng vào hai mục này. Riêng "Thêm vào
 * giỏ" có thể bấm liên tiếp, response về lẫn thứ tự, nên còn đọc lại từ server khi lượt cuối xong.
 */
export function useCartCount() {
  return useQuery({ queryKey: cartKeys.count, queryFn: cartApi.count });
}

export function useCart() {
  return useQuery({ queryKey: cartKeys.cart, queryFn: cartApi.get });
}

/**
 * Sau mutation thành công: giỏ server trả về là sự thật, ghi đè cả hai mục cache; lượt đặt hàng sau
 * phải dùng `Idempotency-Key` mới (cart-revision).
 */
function useStoreCart() {
  const queryClient = useQueryClient();
  return (cart: Cart) => {
    markCartChanged();
    queryClient.setQueryData(cartKeys.cart, cart);
    queryClient.setQueryData(cartKeys.count, cart.totalQuantity);
  };
}

const ADD_TO_CART = ['cart', 'add'] as const;

/**
 * "Thêm vào giỏ" với optimistic update (docs/07 §3):
 *
 * 1. `onMutate` (trước khi gọi API): dừng mọi lần tải số đếm đang chạy để nó không ghi đè số mới,
 *    rồi cộng ngay `quantity` vào mini-cart — khách thấy phản hồi tức thì (OBS-02).
 * 2. `onError`: API từ chối (vượt giới hạn, SKU bị gỡ, mất mạng) → trừ lại đúng phần mình đã cộng
 *    và báo lỗi. Không trả về "số đã nhớ": khách bấm hai lần liền thì số đó không có phần của lượt
 *    kia.
 * 3. `onSuccess`: lấy giỏ server trả về làm sự thật (số có thể khác số đoán, ví dụ tab khác vừa
 *    thêm), báo thành công.
 * 4. `onSettled`: lượt **cuối cùng** đang chạy xong → đọc lại giỏ từ server. Nhiều lượt chồng nhau
 *    thì response cũ có thể về sau và ghi đè số mới; chỉ server biết số đúng (REV-03).
 */
export function useAddToCart() {
  const queryClient = useQueryClient();
  const router = useRouter();
  const storeCart = useStoreCart();

  return useMutation({
    mutationKey: ADD_TO_CART,
    mutationFn: ({ skuId, quantity = 1 }: { skuId: string; quantity?: number }) =>
      cartApi.add(skuId, quantity),
    onMutate: async ({ quantity = 1 }) => {
      await queryClient.cancelQueries({ queryKey: cartKeys.count });
      queryClient.setQueryData<number>(cartKeys.count, (n) => (n ?? 0) + quantity);
    },
    onError: (error, { quantity = 1 }) => {
      if (mayHaveChangedCart(error)) markCartChanged();
      queryClient.setQueryData<number>(cartKeys.count, (n) => Math.max(0, (n ?? 0) - quantity));
      toast.error(cartErrorMessage(error));
    },
    onSuccess: (cart) => {
      storeCart(cart);
      toast.success(t.cart.added, {
        action: { label: t.cart.viewCart, onClick: () => router.push(routes.cart) },
      });
    },
    onSettled: () => {
      // Lượt đang kết thúc vẫn được đếm: 1 nghĩa là không còn lượt nào khác.
      if (queryClient.isMutating({ mutationKey: ADD_TO_CART }) === 1) {
        void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
      }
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
      if (mayHaveChangedCart(error)) markCartChanged();
      toast.error(cartErrorMessage(error));
      // giỏ trên màn hình có thể đã cũ (tab khác vừa sửa): tải lại
      void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
    },
  });
}
