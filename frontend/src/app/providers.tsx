'use client';

import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { CartSync } from '@/features/cart';
import { SessionWatcher } from '@/features/identity';

/**
 * Server state phía client (docs/07 §3). Mỗi phiên trình duyệt một QueryClient. 30 giây là mặc định
 * cho dữ liệu ít đổi; giỏ và báo giá tự đặt `staleTime: 0` (REV-07 T-8).
 */
export function Providers({ children }: { children: React.ReactNode }) {
  const [client] = useState(
    () => new QueryClient({ defaultOptions: { queries: { staleTime: 30_000, retry: 1 } } }),
  );
  return (
    <QueryClientProvider client={client}>
      <SessionWatcher />
      <CartSync />
      {children}
    </QueryClientProvider>
  );
}
