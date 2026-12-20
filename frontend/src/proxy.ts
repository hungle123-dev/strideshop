import { NextResponse, type NextRequest } from 'next/server';
import { request as api, type ApiResponse } from '@/shared/lib/http';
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
export async function proxy(request: NextRequest) {
  const path = request.nextUrl.pathname;
  if (path.startsWith('/products/') || path.startsWith('/categories/')) {
    return checkCatalog(request);
  }
  if (request.cookies.get('signed_in')?.value === '1') return NextResponse.next();
  const { pathname, search } = request.nextUrl;
  return NextResponse.redirect(new URL(authLink(routes.login, pathname + search), request.url));
}

// Sau khi Next stream shell, notFound() chỉ còn đổi được nội dung, không đổi được mã HTTP.
// Chỉ kiểm tra lượt mở tài liệu. Điều hướng RSC và prefetch đã có kiểm tra ở trang.
async function checkCatalog(request: NextRequest) {
  if (request.headers.has('rsc') || request.headers.has('next-router-prefetch')) {
    return NextResponse.next();
  }
  const parts = request.nextUrl.pathname.split('/').filter(Boolean);
  const options = { signal: AbortSignal.timeout(1500) };
  try {
    if (parts[0] === 'products') {
      const code = decodeURIComponent(parts[2]);
      if (/^[A-Z0-9]{4,12}$/.test(code)) {
        const cards = await api<ApiResponse<unknown[]>>('/products/cards?code=' + code, options);
        if (cards.data.length) return NextResponse.next();
      }
    } else {
      const { data } = await api<ApiResponse<Category[]>>('/categories/tree', options);
      if (hasCategory(data, decodeURIComponent(parts[1]))) return NextResponse.next();
    }
  } catch {
    // API chậm hoặc lỗi không có nghĩa sản phẩm đã bị gỡ. Để trang dùng cache và xử lý lỗi.
    return NextResponse.next();
  }
  return NextResponse.rewrite(new URL('/missing', request.url), { status: 404 });
}

type Category = { slug: string; children: Category[] };
function hasCategory(nodes: Category[], slug: string): boolean {
  return nodes.some((node) => node.slug === slug || hasCategory(node.children, slug));
}

export const config = {
  matcher: ['/account/:path*', '/admin/:path*', '/products/:slug/:code', '/categories/:slug'],
};
