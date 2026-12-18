'use client';

import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { cartKeys } from '../api/cart.client';
import { watchCartChanges } from '../lib/cart-sync';

/** Báo giá checkout cũng dựng từ giỏ: đọc lại cùng lúc (khóa của `orderingKeys.allQuotes`). */
const QUOTES = ['checkout', 'quote'] as const;

/**
 * Đặt một lần ở gốc app, không vẽ gì (REV-07, U-3). Tab khác vừa sửa giỏ, đặt đơn hay hủy đơn chưa
 * trả thì đọc lại giỏ và báo giá: không tab nào còn giữ một giỏ đã cũ để khách bấm tiếp trên nó.
 */
export function CartSync() {
  const queryClient = useQueryClient();
  useEffect(
    () =>
      watchCartChanges(() => {
        void queryClient.invalidateQueries({ queryKey: cartKeys.cart });
        void queryClient.invalidateQueries({ queryKey: QUOTES });
      }),
    [queryClient],
  );
  return null;
}
