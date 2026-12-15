import { routes, withQuery } from '@/shared/lib/routes';

/** Tên miền không có thật, chỉ để đọc `next` giống hệt cách trình duyệt đọc. */
const BASE = 'http://shop.invalid';
const AUTH_PAGES: string[] = [
  routes.login,
  routes.register,
  routes.forgotPassword,
  routes.resetPassword,
];

/**
 * `?next=` là chữ trên URL, ai cũng gửi được link `…/login?next=https://trang-gia`. Chỉ nhận đường
 * dẫn trong shop; còn lại về trang chủ.
 *
 * Không tự dò chuỗi `//`: trình duyệt còn coi `/\`, `/<tab>/` là `//`. Để `URL` đọc rồi xem nó có rời
 * khỏi `BASE` không. Đọc xong vẫn phải xem lại `//`, vì `/.//evil.com` rút gọn thành `//evil.com`.
 */
export function safeNext(raw: string | null): string {
  if (!raw?.startsWith('/')) return routes.home;
  let url: URL;
  try {
    url = new URL(raw, BASE);
  } catch {
    return routes.home;
  }
  if (url.origin !== BASE || url.pathname.startsWith('//')) return routes.home;
  // quay lại chính trang đăng nhập thì thành vòng lặp
  if (AUTH_PAGES.includes(url.pathname)) return routes.home;
  return url.pathname + url.search + url.hash;
}

/** Link tới trang đăng nhập/đăng ký, nhớ chỗ khách đang đứng. */
export function authLink(page: '/login' | '/register', next: string): string {
  const back = safeNext(next);
  return withQuery(page, back === routes.home ? '' : new URLSearchParams({ next: back }));
}
