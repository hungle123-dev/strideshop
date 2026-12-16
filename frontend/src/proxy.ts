import { NextResponse, type NextRequest } from 'next/server';
import { authLink } from '@/features/identity/server';
import { routes } from '@/shared/lib/routes';

/**
 * Khách chưa đăng nhập mở `/account/*`, `/admin/*` thì sang trang đăng nhập ngay, không phải tải
 * trang rồi mới bị đưa đi (WEB-13). Cookie `signed_in` chỉ là gợi ý, ai cũng tự đặt được: quyền xem đơn do API kiểm,
 * vai trò nhân viên do `StaffGate` và API kiểm (WEB-16).
 *
 * Cookie này là `SameSite=Strict` nên bấm link từ trang khác (ví dụ email) thì server không thấy. Khách
 * ghé qua trang đăng nhập, ở đó trình duyệt thấy cookie và tự quay lại.
 */
export function proxy(request: NextRequest) {
  if (request.cookies.get('signed_in')?.value === '1') return NextResponse.next();
  const { pathname, search } = request.nextUrl;
  return NextResponse.redirect(new URL(authLink(routes.login, pathname + search), request.url));
}

export const config = { matcher: ['/account/:path*', '/admin/:path*'] };
