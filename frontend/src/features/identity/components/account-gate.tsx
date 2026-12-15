'use client';

import { useRouter } from 'next/navigation';
import { useEffect } from 'react';
import { routes } from '@/shared/lib/routes';
import { useSession } from '../hooks/use-session';
import { authLink } from '../lib/next-path';

/**
 * Lớp thứ hai cho `/account/*` (WEB-13). `proxy.ts` đã chặn người không có cookie `signed_in`; ở đây lo
 * trường hợp cookie còn mà phiên đã hết, hoặc hết phiên lúc đang xem. Dữ liệu vẫn do API giữ, hai lớp
 * này chỉ đưa khách về đúng chỗ.
 *
 * `unknown` vẫn vẽ trang: request của trang tự chờ xin lại phiên, và nếu backend lỗi thì trang hiện
 * được câu báo lỗi với nút thử lại, thay vì trắng mãi.
 */
export function AccountGate({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const isGuest = useSession().status === 'guest';

  useEffect(() => {
    if (!isGuest) return;
    const { pathname, search } = window.location;
    router.replace(authLink(routes.login, pathname + search));
  }, [isGuest, router]);

  return isGuest ? null : children;
}
