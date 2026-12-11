import type { NextConfig } from 'next';

/** Backend: Server Component gọi thẳng, trình duyệt đi qua rewrite cùng domain (docs/07 §5). */
const API_INTERNAL_URL = process.env.API_INTERNAL_URL ?? 'http://localhost:8080';

const nextConfig: NextConfig = {
  output: 'standalone',
  cacheComponents: true,
  partialPrefetching: true,
  images: {
    // Ảnh seed là SVG ở /seed-img (WEB-08): next/image tự bỏ qua tối ưu với file .svg.
    // Ảnh thật (M5) sẽ thêm host của kho ảnh vào đây.
    remotePatterns: [new URL('http://localhost:3000/seed-img/**')],
  },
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
