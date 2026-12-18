'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { cartApi, cartKeys } from '../api/cart.client';
import { cartErrorMessage } from '../lib/cart-errors';
import { announceCartChanged } from '../lib/cart-sync';
import type { Cart } from '../lib/types';

/**
 * Giỏ hàng phía client (CART-02, docs/07 §3). Hai mục cache:
 * - `cartKeys.count`: số trên mini-cart, có ở mọi trang.
 * - `cartKeys.cart`: cả giỏ, chỉ trang giỏ dùng.
 *
 * Giỏ là dữ liệu đổi nhiều nhất và dùng chung giữa các tab, nên **không bao giờ coi là còn mới**
 * (`staleTime: 0`, REV-07 T-8): mở trang, quay lại tab là đọc lại. Tab khác sửa giỏ thì
 * `CartSync` đọc lại ngay (U-3).
 */
export function useCartCount() {
  return useQuery({ queryKey: cartKeys.count, queryFn: cartApi.count, staleTime: 0 });
}

export function useCart() {
  return useQuery({ queryKey: cartKeys.cart, queryFn: cartApi.get, staleTime: 0 });
}

/**
 * Mọi lần sửa giỏ của tab này chạy **lần lượt** (REV-07 T-4): lần sau chờ lần trước xong. Nhờ vậy
 * response không bao giờ về lẫn thứ tự, và lần thêm thứ hai của khách vãng lai đi kèm cookie giỏ mà
 * lần đầu vừa nhận, không tạo giỏ thứ hai (TD-22).
 */
const CART_WRITES = { id: 'cart' };

/** Sau mutation thành công: giỏ server trả về là sự thật, ghi đè cả hai mục cache, báo tab khác. */
function useStoreCart() {
  const queryClient = useQueryClient();
  return (cart: Cart) => {
    queryClient.setQueryData(cartKeys.cart, cart);
    queryClient.setQueryData(cartKeys.count, cart.totalQuantity);
    announceCartChanged();
  };
}

/**
 * "Thêm vào giỏ" với optimistic update (docs/07 §3):
 *
 * 1. `onMutate` (trước khi gọi API): dừng mọi lần tải số đếm đang chạy để nó không ghi đè số mới,
 *    rồi cộng ngay `quantity` vào mini-cart — khách thấy phản hồi tức thì (OBS-02).
 * 2. `onError`: API từ chối (vượt giới hạn, SKU bị gỡ, mất mạng) → trừ lại đúng phần mình đã cộng
 *    và báo lỗi. Không trả về "số đã nhớ": khách bấm hai lần liền thì số đó không có phần của lượt
 *    kia.
 * 3. `onSuccess`: lấy giỏ server trả về làm sự thật, báo thành công. Các lượt chạy lần lượt
 *    (`scope`), nên giỏ của lượt về sau cùng là giỏ mới nhất.
 */
export function useAddToCart() {
  const queryClient = useQueryClient();
  const router = useRouter();
  const storeCart = useStoreCart();

  return useMutation({
    scope: CART_WRITES,
    mutationFn: ({ skuId, quantity = 1 }: { skuId: string; quantity?: number }) =>
      cartApi.add(skuId, quantity),
    onMutate: async ({ quantity = 1 }) => {
      await queryClient.cancelQueries({ queryKey: cartKeys.count });
      queryClient.setQueryData<number>(cartKeys.count, (n) => (n ?? 0) + quantity);
    },
    onError: (error, { quantity = 1 }) => {
      queryClient.setQueryData<number>(cartKeys.count, (n) => Math.max(0, (n ?? 0) - quantity));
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
    scope: CART_WRITES,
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
