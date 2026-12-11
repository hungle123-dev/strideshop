/**
 * Gọi backend bằng `fetch` (không axios, D-2): Next.js cache và dedupe theo `fetch`.
 *
 * - Trên server (Server Component, Route Handler): gọi thẳng `API_INTERNAL_URL`.
 * - Trên trình duyệt: gọi `/api/v1/*` cùng domain, rewrite trong next.config.ts chuyển tiếp tới
 *   backend, để cookie HttpOnly đi kèm và không cần CORS (docs/07 §5).
 *
 * Lỗi luôn là `application/problem+json` (docs/06 §3) và được đổi thành `ApiError`.
 */

export const API_PREFIX = '/api/v1';

/** Thân lỗi problem+json của backend; `code` là mã ổn định để frontend rẽ nhánh. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  code?: string;
  requestId?: string;
  errors?: { field: string; message: string }[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly problem: ProblemDetail;

  constructor(problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? `HTTP ${problem.status}`);
    this.name = 'ApiError';
    this.status = problem.status;
    this.code = problem.code ?? 'UNKNOWN';
    this.problem = problem;
  }
}

/** Vỏ response không phân trang (UIApiResponse của backend). */
export interface ApiResponse<T> {
  data: T;
}

/** Vỏ response phân trang (UIPageResponse): `number` đếm từ 1. */
export interface PageResponse<T> {
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  numberOfElements: number;
  content: T[];
}

export function apiUrl(path: string): string {
  if (typeof window !== 'undefined') return `${API_PREFIX}${path}`;
  const base = process.env.API_INTERNAL_URL ?? 'http://localhost:8080';
  return `${base}${API_PREFIX}${path}`;
}

async function toApiError(res: Response): Promise<ApiError> {
  const type = res.headers.get('content-type') ?? '';
  if (type.includes('json')) {
    try {
      const body = (await res.json()) as Partial<ProblemDetail>;
      return new ApiError({ ...body, status: res.status });
    } catch {
      // thân lỗi không phải JSON hợp lệ: rơi xuống lỗi chung bên dưới
    }
  }
  return new ApiError({ status: res.status, title: res.statusText });
}

/** `fetch` tới backend; trả JSON đã parse, `undefined` khi 204; lỗi HTTP ném `ApiError`. */
export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json');
  if (init.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const res = await fetch(apiUrl(path), { ...init, headers });
  if (!res.ok) throw await toApiError(res);
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

/** Gọi endpoint trả `UIApiResponse` và bóc lấy `data`. */
export async function apiData<T>(path: string, init?: RequestInit): Promise<T> {
  return (await apiFetch<ApiResponse<T>>(path, init)).data;
}
