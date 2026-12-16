import { ApiError, apiData, apiFetch, type PageResponse } from '@/shared/lib/api-client';
import { routes, withQuery } from '@/shared/lib/routes';
import { currentToken } from '@/shared/lib/session';
import type { Schemas } from '@/shared/lib/api-types';
import type {
  AddColorwayRequest,
  AddSkuRequest,
  AdminCategory,
  AdminProduct,
  AdminProductSummary,
  EditColorwayRequest,
  ProductLastEdit,
  ProductRequest,
  SkuStock,
} from '../lib/types';

const send = (method: 'POST' | 'PUT', path: string, body: unknown) =>
  apiData<AdminProduct>(`/admin${path}`, {
    method,
    cache: 'no-store',
    body: JSON.stringify(body),
  });
const read = <T>(path: string) => apiData<T>(`/admin${path}`, { cache: 'no-store' });

/**
 * API quản trị catalog (docs/06 §4.5), chỉ `ADMIN`. Mọi lệnh sửa nhận `version` của sản phẩm admin đang
 * xem và trả cả sản phẩm với `version` mới.
 */
export const adminCatalogApi = {
  products: (query: string) =>
    apiFetch<PageResponse<AdminProductSummary>>(withQuery('/admin/products', query), {
      cache: 'no-store',
    }),
  categories: () => read<AdminCategory[]>('/categories'),
  product: (id: string) => read<AdminProduct>(`/products/${encodeURIComponent(id)}`),
  lastEdit: (id: string) => read<ProductLastEdit>(`/products/${encodeURIComponent(id)}/last-edit`),
  stock: (id: string) => read<SkuStock[]>(`/products/${encodeURIComponent(id)}/stock`),

  createProduct: (body: ProductRequest) => send('POST', '/products', body),
  editProduct: (id: string, version: number, body: ProductRequest) =>
    send('PUT', `/products/${id}`, { ...body, version }),
  publish: (id: string, version: number) => send('POST', `/products/${id}/publish`, { version }),
  archive: (id: string, version: number) => send('POST', `/products/${id}/archive`, { version }),
  addColorway: (productId: string, body: AddColorwayRequest) =>
    send('POST', `/products/${productId}/colorways`, body),
  editColorway: (id: string, body: EditColorwayRequest) => send('PUT', `/colorways/${id}`, body),
  changeImages: (colorwayId: string, version: number, images: string[]) =>
    send('PUT', `/colorways/${colorwayId}/images`, { version, images }),
  addSku: (colorwayId: string, body: AddSkuRequest) =>
    send('POST', `/colorways/${colorwayId}/skus`, body),
  hideSku: (id: string, version: number, hidden: boolean) =>
    send('PUT', `/skus/${id}`, { version, hidden }),

  adjustStock: (skuId: string, body: string, idempotencyKey: string) =>
    apiData<SkuStock>(`/admin/skus/${skuId}/stock-adjustments`, {
      method: 'POST',
      cache: 'no-store',
      headers: { 'Idempotency-Key': idempotencyKey },
      body,
    }),
};

/**
 * Tải một file thẳng lên kho ảnh (ADM-02), trả địa chỉ để gắn vào phối màu. Request tới kho không qua
 * `apiFetch`: kho ở domain khác, không được gửi access token cho nó.
 */
export async function uploadImage(file: File): Promise<string> {
  const { uploadUrl, contentType, imageUrl } = await apiData<Schemas['ImageUploadResponse']>(
    '/admin/media/presigned-upload',
    {
      method: 'POST',
      cache: 'no-store',
      body: JSON.stringify({ contentType: file.type, sizeBytes: file.size }),
    },
  );
  const stored = await fetch(uploadUrl, {
    method: 'PUT',
    headers: { 'Content-Type': contentType },
    body: file,
  }).catch(() => undefined);
  // cùng mã lỗi với lúc backend không gọi được kho: admin chỉ cần biết ảnh chưa lên
  if (!stored?.ok) throw new ApiError({ status: 503, code: 'IMAGE_STORAGE_UNAVAILABLE' });
  return imageUrl;
}

/** Báo server Next bỏ bản cache của sản phẩm này, để cửa hàng thấy ngay (M5 plan D-9). */
export async function refreshShop(productId: string): Promise<void> {
  const response = await fetch(routes.refreshShop(productId), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ accessToken: await currentToken() }),
  });
  if (!response.ok) throw new Error(`Refreshing the shop answered ${response.status}`);
}

export const adminCatalogKeys = {
  lists: ['admin-products'] as const,
  list: (query: string) => ['admin-products', query] as const,
  categories: ['admin-categories'] as const,
  product: (id: string) => ['admin-product', id] as const,
  lastEdit: (id: string, version: number) => ['admin-product-last-edit', id, version] as const,
  stock: (id: string) => ['admin-product-stock', id] as const,
  edits: (id: string) => ['admin-product-edit', id] as const,
};
