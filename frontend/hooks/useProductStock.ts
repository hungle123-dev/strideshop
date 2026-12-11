'use client';

import { useQuery } from '@tanstack/react-query';
import { apiData } from '@/lib/api/client';
import type { ProductDetail, ProductSize } from '@/lib/api/types';

/**
 * Size + tình trạng còn hàng lấy lại ở client (WEB-05): trang PDP được cache tới 10 phút, tồn kho
 * thì đổi liên tục. Dữ liệu từ server dùng làm giá trị ban đầu, coi như đã cũ nên được tải lại
 * ngay khi trang mở; API PDP không cache (`ProductController`).
 */
export function useProductStock(code: string, initial: ProductSize[]): ProductSize[] {
  const { data } = useQuery({
    queryKey: ['product-stock', code],
    queryFn: async () =>
      (await apiData<ProductDetail>(`/products/${encodeURIComponent(code)}`, { cache: 'no-store' }))
        .colorway.sizes,
    initialData: initial,
    initialDataUpdatedAt: 0,
    staleTime: 0,
  });
  return data;
}
