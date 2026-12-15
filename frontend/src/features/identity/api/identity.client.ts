import { apiData, apiFetch } from '@/shared/lib/api-client';
import type { Account } from '@/shared/lib/session';
import type { Credentials } from '../lib/account-schema';

/** Đăng nhập, làm mới, đăng xuất đụng tới token nên nằm ở `shared/lib/session.ts`. */
export const identityApi = {
  register: (credentials: Credentials) =>
    apiData<Account>('/auth/register', { method: 'POST', body: JSON.stringify(credentials) }),
  /** Luôn 202, có tài khoản hay không (AUTH-03): không bao giờ nói được email có tài khoản không. */
  forgotPassword: (email: string) =>
    apiFetch<void>('/auth/password/forgot', { method: 'POST', body: JSON.stringify({ email }) }),
  /** Đổi xong thì mọi phiên, kể cả phiên của trình duyệt này, đã bị hủy. */
  resetPassword: (token: string, password: string) =>
    apiFetch<void>('/auth/password/reset', {
      method: 'POST',
      body: JSON.stringify({ token, password }),
    }),
};
