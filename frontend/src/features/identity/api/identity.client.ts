import { apiData } from '@/shared/lib/api-client';
import type { Account } from '@/shared/lib/session';
import type { Credentials } from '../lib/account-schema';

/** Đăng nhập, làm mới, đăng xuất đụng tới token nên nằm ở `shared/lib/session.ts`. */
export const identityApi = {
  register: (credentials: Credentials) =>
    apiData<Account>('/auth/register', { method: 'POST', body: JSON.stringify(credentials) }),
};
