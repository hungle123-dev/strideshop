import { apiData } from '@/shared/lib/api-client';
import type { ProductDetail, ProductSize } from '../lib/types';

/** Size + tồn kho mới nhất (API PDP không cache). */
export async function fetchProductSizes(code: string): Promise<ProductSize[]> {
  const product = await apiData<ProductDetail>(`/products/${encodeURIComponent(code)}`, {
    cache: 'no-store',
  });
  return product.colorway.sizes;
}
