'use client';

import { useQuery } from '@tanstack/react-query';
import { fetchProductSizes } from '../api/catalog.client';
import type { ProductSize } from '../lib/types';

/**
 * Size + tình trạng còn hàng lấy lại ở client (WEB-05): trang PDP được cache tới 10 phút, tồn kho
 * thì đổi liên tục. Dữ liệu từ server dùng làm giá trị ban đầu, coi như đã cũ nên được tải lại
 * ngay khi trang mở.
 */
export function useProductStock(code: string, initial: ProductSize[]): ProductSize[] {
  const { data } = useQuery({
    queryKey: ['product-detail', 'stock', code],
    queryFn: () => fetchProductSizes(code),
    initialData: initial,
    initialDataUpdatedAt: 0,
    staleTime: 0,
  });
  return data;
}
