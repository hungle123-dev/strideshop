/**
 * Phiên đăng nhập phía trình duyệt (WEB-12, docs/08 §1).
 *
 * - **Access token** (15 phút) chỉ nằm trong biến của file này: không `localStorage`, không cookie.
 *   Tải lại trang là mất, và được xin lại bằng refresh token.
 * - **Refresh token** nằm trong cookie `HttpOnly`, code ở đây không đọc được. Cookie `signed_in` cho
 *   biết có nó hay không, để khách vãng lai khỏi tốn một request hỏi thử (M4 plan D-5). `signed_in`
 *   chỉ là gợi ý: ai cũng tự đặt được, quyền thật do API kiểm.
 *
 * Mỗi refresh token chỉ đổi được **một lần**; đổi lại cái đã dùng thì server tưởng bị trộm và hủy cả
 * phiên. Vì vậy có hai lớp xếp hàng:
 * 1. Trong một tab: nhiều request cùng nhận 401 thì chờ chung một lần đổi (`renewing`).
 * 2. Giữa các tab: `navigator.locks` cho mỗi lúc một tab động vào cookie phiên. Tab sau gửi cookie
 *    mà tab trước vừa nhận. Đăng nhập, đăng xuất cũng xếp hàng ở đây, để kết quả đổi token của phiên
 *    cũ không về sau và ghi đè cookie của phiên mới.
 *
 * Không import React: hook nằm ở `features/identity`.
 */
import type { Schemas } from './api-types';
import { ApiError, request, type ApiResponse } from './http';

export type Account = Schemas['AccountResponse'];

/** `unknown`: trang vừa mở, chưa biết có phiên hay không. */
export type SessionState =
  { status: 'unknown' } | { status: 'guest' } | { status: 'signed-in'; account: Account };

export const UNKNOWN_SESSION: SessionState = { status: 'unknown' };
const GUEST: SessionState = { status: 'guest' };

const LOCK = 'strideshop.session';
const CHANNEL = 'strideshop.session';
const MAX_RACES = 3;
/** Request treo mà giữ khóa thì mọi tab chờ theo, nên phải có hạn. */
const TIMEOUT_MS = 15_000;

let accessToken: string | null = null;
let state: SessionState = UNKNOWN_SESSION;
let renewing: Promise<string | null> | null = null;
let channel: BroadcastChannel | null = null;
const listeners = new Set<() => void>();

// ---------------------------------------------------------------- đọc

export const sessionState = (): SessionState => state;

export function accountId(of: SessionState = state): string | null {
  return of.status === 'signed-in' ? of.account.id : null;
}

/** Vào được khu vực `/admin`. Chỉ để vẽ giao diện: quyền thật do API kiểm. */
export const isStaff = (account: Account): boolean => account.role !== 'CUSTOMER';

/** Vào được phần catalog của `/admin` (WEB-15). Cũng chỉ để vẽ giao diện. */
export const isAdmin = (account: Account): boolean => account.role === 'ADMIN';

export function subscribeSession(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

// ---------------------------------------------------------------- token cho apiFetch

/** Token để gửi kèm request; `null` là khách vãng lai. Trang vừa mở mà có phiên thì chờ xin token. */
export async function currentToken(): Promise<string | null> {
  return accessToken ?? renewToken(null);
}

/**
 * Token mới thay cho `rejected` (cái vừa bị API trả 401). `null`: không còn phiên. Lỗi mạng, 5xx thì
 * ném ra và **không** đổi trạng thái: backend chập chờn không có nghĩa là khách đã đăng xuất.
 */
export async function renewToken(rejected: string | null): Promise<string | null> {
  // 401 về muộn: request khác đã đổi xong rồi, dùng luôn cái mới.
  if (accessToken !== null && accessToken !== rejected) return accessToken;
  // Khách vãng lai: không phải xếp hàng chờ khóa.
  if (!hasSessionCookie()) return becomeGuest();
  renewing ??= exclusively(exchange).finally(() => {
    renewing = null;
  });
  return renewing;
}

async function exchange(): Promise<string | null> {
  for (let attempt = 1; ; attempt++) {
    // Xem lại ở mỗi lượt: lúc chờ khóa, tab khác có thể đã đăng xuất.
    if (!hasSessionCookie()) return becomeGuest();
    try {
      return accept(await post<Schemas['SignedInResponse']>('/auth/refresh'));
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) return becomeGuest();
      // Trình duyệt không có navigator.locks: tab khác vừa đổi, cookie mới đã về, gửi lại là được.
      const raced = error instanceof ApiError && error.code === 'REFRESH_RACED';
      if (!raced || attempt === MAX_RACES) throw error;
      await new Promise((resolve) => setTimeout(resolve, 200 * attempt));
    }
  }
}

// ---------------------------------------------------------------- đăng nhập, đăng xuất

/**
 * `beforeAnnounced` chạy khi đã có token nhưng **chưa ai biết** là đã đăng nhập: việc phải xong trước
 * khi trang tải dữ liệu của tài khoản, ví dụ gộp giỏ. Nó tự xử lý lỗi của mình, và phải gọi API bằng
 * `request` với token này; `apiFetch` sẽ chờ chính cái khóa đang giữ ở đây.
 */
export async function signIn(
  credentials: Schemas['LoginRequest'],
  beforeAnnounced: (accessToken: string) => Promise<void> = async () => {},
): Promise<void> {
  await exclusively(async () => {
    const signedIn = await post<Schemas['SignedInResponse']>('/auth/login', credentials);
    await beforeAnnounced(signedIn.accessToken);
    accept(signedIn);
  });
  tellOtherTabs('signed-in');
}

/**
 * Kết thúc phiên ở server. Lỗi thì ném ra: khách phải biết là mình **chưa** đăng xuất. Xong thì bên gọi
 * phải tải lại cả trang (`useSignOut`), nên ở đây không dọn bộ nhớ.
 */
export async function signOut(): Promise<void> {
  await exclusively(() => post('/auth/logout'));
  forgetWhatWasTyped();
  tellOtherTabs('signed-out');
}

/**
 * Bản nháp checkout nằm trong `sessionStorage` của từng tab (REV-07, Q-3), và tải lại trang không
 * xóa nó. Máy dùng chung: người sau không được thấy địa chỉ người trước vừa gõ, ở bất kỳ tab nào.
 */
const PERSONAL_DRAFTS = 'strideshop.checkout.';

function forgetWhatWasTyped(): void {
  try {
    for (const key of Object.keys(sessionStorage)) {
      if (key.startsWith(PERSONAL_DRAFTS)) sessionStorage.removeItem(key);
    }
  } catch {
    // sessionStorage bị chặn: không có gì để xóa
  }
}

/**
 * Theo dõi việc xảy ra ngoài tab này. `reload` tải lại cả trang: đăng xuất ở tab kia thì tab này cũng
 * phải quên sạch, kể cả form đang gõ dở.
 */
export function watchOtherTabs(reload: () => void): () => void {
  const onMessage = ({ data }: MessageEvent) => {
    if (data === 'signed-out') {
      forgetWhatWasTyped();
      return reload();
    }
    accessToken = null;
    renewToken(null).catch(() => {}); // lỗi mạng: request sau tự thử lại
  };
  // Đăng xuất rồi bấm Back: trình duyệt dựng lại nguyên trang cũ từ bộ nhớ, còn cả token và dữ liệu.
  const onPageShow = (event: PageTransitionEvent) => {
    if (event.persisted && state.status === 'signed-in' && !hasSessionCookie()) {
      forgetWhatWasTyped();
      reload();
    }
  };
  const tabs = openChannel();
  tabs?.addEventListener('message', onMessage);
  window.addEventListener('pageshow', onPageShow);
  return () => {
    tabs?.removeEventListener('message', onMessage);
    window.removeEventListener('pageshow', onPageShow);
  };
}

// ---------------------------------------------------------------- bên trong

function accept({ accessToken: token, account }: Schemas['SignedInResponse']): string {
  accessToken = token;
  const known = state.status === 'signed-in' ? state.account : null;
  // Cùng người, cùng vai trò: giữ nguyên object để giao diện không vẽ lại mỗi lần đổi token.
  if (known?.id !== account.id || known.role !== account.role) {
    changeState({ status: 'signed-in', account });
  }
  return token;
}

function becomeGuest(): null {
  accessToken = null;
  if (state.status !== 'guest') changeState(GUEST);
  return null;
}

function changeState(next: SessionState): void {
  state = next;
  listeners.forEach((listener) => listener());
}

function hasSessionCookie(): boolean {
  return document.cookie.split('; ').includes('signed_in=1');
}

async function post<T>(path: string, body?: unknown): Promise<T> {
  const response = await request<ApiResponse<T> | undefined>(path, {
    method: 'POST',
    cache: 'no-store',
    signal: AbortSignal.timeout(TIMEOUT_MS),
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  return response?.data as T;
}

/** `navigator.locks` chỉ có ở HTTPS và localhost; thiếu thì còn lớp 409 `REFRESH_RACED` của server. */
async function exclusively<T>(work: () => Promise<T>): Promise<T> {
  return navigator.locks ? await navigator.locks.request(LOCK, work) : work();
}

function openChannel(): BroadcastChannel | null {
  if (typeof BroadcastChannel === 'undefined') return null;
  return (channel ??= new BroadcastChannel(CHANNEL));
}

function tellOtherTabs(event: 'signed-in' | 'signed-out'): void {
  openChannel()?.postMessage(event);
}
