/** Cấu hình chung của site, đọc từ biến môi trường (xem `.env.example`). */

export const SITE_NAME = 'StrideShop';

/** URL gốc tuyệt đối (canonical, Open Graph, sitemap, JSON-LD), không có `/` cuối. */
export function siteUrl(): string {
  return (process.env.SITE_URL ?? 'http://localhost:3000').replace(/\/$/, '');
}

/** URL backend cho code chạy ở server; trình duyệt luôn đi qua rewrite `/api/v1` cùng domain. */
export function apiInternalUrl(): string {
  return process.env.API_INTERNAL_URL ?? 'http://localhost:8080';
}

/** Kho ảnh sản phẩm (ADM-02), không có `/` cuối. Chỉ server gọi; mặc định là SeaweedFS của compose. */
export function imageOriginUrl(): string {
  return (process.env.IMAGE_ORIGIN_URL ?? 'http://localhost:8333/strideshop-images').replace(
    /\/$/,
    '',
  );
}
