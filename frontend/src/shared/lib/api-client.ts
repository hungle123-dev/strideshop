/**
 * Gọi backend kèm đăng nhập (WEB-12). Mọi feature gọi API qua đây: đang đăng nhập thì request tự có
 * access token, token hết hạn thì tự làm mới. Phần gửi request trần ở `http.ts`, phần giữ và làm mới
 * token ở `session.ts`.
 */
import { ApiError, request, type ApiResponse } from './http';
import { accountId, currentToken, renewToken } from './session';

export { ApiError, API_PREFIX, apiUrl } from './http';
export type { ApiResponse, PageResponse, ProblemDetail } from './http';

/**
 * Gặp 401 `UNAUTHENTICATED` thì làm mới token rồi gửi lại **một lần**. Gửi lại POST cũng an toàn:
 * 401 do lớp bảo mật trả, request chưa chạm tới nghiệp vụ.
 *
 * Không gửi lại khi phiên đã hết, hoặc khi token mới là của tài khoản khác (tab kia vừa đăng nhập
 * người khác): thao tác của người này không được chạy dưới tên người kia, hay lặng lẽ thành của khách
 * vãng lai. Lúc đó giao diện tự tải lại theo người mới (`SessionWatcher`).
 */
export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  // Server Component không có phiên của ai. API `/auth/*` không dùng access token.
  if (typeof window === 'undefined' || path.startsWith('/auth/')) return request<T>(path, init);

  const token = await currentToken();
  if (token === null) return request<T>(path, init);

  const sentAs = accountId();
  try {
    return await request<T>(path, withToken(init, token));
  } catch (error) {
    if (!(error instanceof ApiError && error.code === 'UNAUTHENTICATED')) throw error;
    const renewed = await renewToken(token);
    if (renewed === null || accountId() !== sentAs) throw error;
    return request<T>(path, withToken(init, renewed));
  }
}

/** Gọi endpoint trả `UIApiResponse` và bóc lấy `data`. */
export async function apiData<T>(path: string, init?: RequestInit): Promise<T> {
  return (await apiFetch<ApiResponse<T>>(path, init)).data;
}

function withToken(init: RequestInit, token: string): RequestInit {
  const headers = new Headers(init.headers);
  headers.set('Authorization', `Bearer ${token}`);
  return { ...init, headers };
}
