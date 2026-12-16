'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRef } from 'react';
import { adminCatalogApi, adminCatalogKeys } from '../api/admin-catalog.client';
import { isUncertain } from '../lib/admin-errors';
import type { AdjustStockRequest, SkuStock } from '../lib/types';

/** Nhiều admin cùng sửa nên mở trang là tải lại. */
const ALWAYS_FRESH = { staleTime: 0, retry: false };

export function useAdminProducts(query: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: adminCatalogKeys.list(query),
    queryFn: () => adminCatalogApi.products(query),
  });
}

export function useAdminCategories() {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: adminCatalogKeys.categories,
    queryFn: adminCatalogApi.categories,
  });
}

export function useAdminProduct(id: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: adminCatalogKeys.product(id),
    queryFn: () => adminCatalogApi.product(id),
  });
}

/** Ai vừa sửa; chỉ hỏi khi biết là có người sửa sau `version` mình đang xem. */
export function useLastEdit(id: string, version: number, enabled: boolean) {
  return useQuery({
    ...ALWAYS_FRESH,
    enabled,
    queryKey: adminCatalogKeys.lastEdit(id, version),
    queryFn: () => adminCatalogApi.lastEdit(id),
  });
}

export function useAdminStock(productId: string) {
  return useQuery({
    ...ALWAYS_FRESH,
    queryKey: adminCatalogKeys.stock(productId),
    queryFn: () => adminCatalogApi.stock(productId),
  });
}

/**
 * Chỉnh kho một SKU. Request mất câu trả lời thì không biết kho đã cộng hay chưa; bấm lại **cùng nội
 * dung** dùng lại `Idempotency-Key` cũ, server trả kết quả cũ chứ không cộng lần nữa. Đổi nội dung, hoặc
 * lần trước đã có kết quả rõ ràng, là một lần chỉnh mới với key mới.
 */
export function useAdjustStock(productId: string, skuId: string) {
  const queryClient = useQueryClient();
  const attempt = useRef<{ key: string; body: string } | null>(null);
  const mutation = useMutation({
    mutationFn: (request: AdjustStockRequest) => {
      const body = JSON.stringify(request);
      if (attempt.current?.body !== body) attempt.current = { key: crypto.randomUUID(), body };
      return adminCatalogApi.adjustStock(skuId, body, attempt.current.key);
    },
    onSuccess: (stock) => {
      attempt.current = null;
      queryClient.setQueryData<SkuStock[]>(adminCatalogKeys.stock(productId), (rows) =>
        rows?.map((row) => (row.skuId === skuId ? stock : row)),
      );
    },
    onError: (error) => {
      if (!isUncertain(error)) attempt.current = null;
      void queryClient.invalidateQueries({ queryKey: adminCatalogKeys.stock(productId) });
    },
  });
  return {
    ...mutation,
    /** Đóng hộp thoại: lần chỉnh này bỏ, mở lại là lần mới. Bảng tồn đã tải lại nên thấy số thật. */
    forget: () => {
      attempt.current = null;
      mutation.reset();
    },
  };
}
