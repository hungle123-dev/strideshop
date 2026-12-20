/**
 * Mọi đường dẫn của shop dựng ở đây (ADR-0009): đổi cấu trúc URL chỉ sửa một file, không còn
 * chuỗi `/products/...` ghép tay rải rác trong component.
 */
export const routes = {
  home: '/',
  cart: '/cart',
  wishlist: '/wishlist',
  checkout: '/checkout',
  orderPayment: (orderNumber: string) => `/checkout/payment/${orderNumber}`,
  orderConfirmation: (orderNumber: string) => `/checkout/confirmation/${orderNumber}`,
  login: '/login',
  register: '/register',
  forgotPassword: '/forgot-password',
  resetPassword: '/reset-password',
  orders: '/account/orders',
  /** Tra cứu bằng mã đơn và email (ORD-13); link trong email đơn hàng có sẵn `?number=`. */
  orderLookup: '/orders/lookup',
  addresses: '/account/addresses',
  order: (orderNumber: string) => `/account/orders/${orderNumber}`,
  admin: '/admin',
  staffOrders: '/admin/orders',
  staffOrder: (orderNumber: string) => `/admin/orders/${orderNumber}`,
  adminProducts: '/admin/products',
  adminNewProduct: '/admin/products/new',
  adminProduct: (id: string) => `/admin/products/${id}`,
  refreshShop: (productId: string) => `/admin/products/${productId}/refresh-shop`,
  category: (slug: string) => `/categories/${slug}`,
  /** Trang kết quả tìm kiếm (WEB-17); ô tìm kiếm ở header gửi tới đây khi nhấn Enter. */
  search: (q: string, filters = new URLSearchParams()) => {
    const params = new URLSearchParams(q ? { q } : {});
    filters.forEach((value, key) => params.set(key, value));
    return withQuery('/search', params);
  },
  product: (slug: string, code: string) => `/products/${slug}/${code}`,
} as const;

/** Thêm query string (đã chuẩn hóa) vào đường dẫn; rỗng thì giữ nguyên. */
export function withQuery(path: string, query: URLSearchParams | string): string {
  const q = query.toString();
  return q ? `${path}?${q}` : path;
}
