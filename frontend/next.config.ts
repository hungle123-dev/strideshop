import type { NextConfig } from 'next';

/** Backend: Server Component gọi thẳng, trình duyệt đi qua rewrite cùng domain (docs/07 §5). */
const API_INTERNAL_URL = process.env.API_INTERNAL_URL ?? 'http://localhost:8080';

const nextConfig: NextConfig = {
  output: 'standalone',
  cacheComponents: true,
  partialPrefetching: true,
  // Ảnh seed là SVG cùng domain ở /seed-img (WEB-08): next/image tự bỏ qua tối ưu với file .svg.
  // Ảnh thật (M5) nằm ở host khác thì khai báo host đó ở `images.remotePatterns`.
  turbopack: {
    rules: {
      '*.css': {
        loaders: ['@tailwindcss/turbopack'],
        as: '*.css',
      },
    },
  },
  async rewrites() {
    // Cookie HttpOnly (cart_id) chỉ đi kèm request cùng domain, nên client không gọi thẳng :8080.
    return [{ source: '/api/v1/:path*', destination: `${API_INTERNAL_URL}/api/v1/:path*` }];
  },
};

export default nextConfig;
