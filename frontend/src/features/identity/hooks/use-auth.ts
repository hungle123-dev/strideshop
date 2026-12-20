'use client';

import { useMutation } from '@tanstack/react-query';
import { toast } from 'sonner';
import { mergeGuestCart, mergeGuestWishlist } from '@/features/cart';
import { t } from '@/shared/i18n';
import { reloadAt } from '@/shared/lib/browser';
import { routes } from '@/shared/lib/routes';
import { signIn, signOut } from '@/shared/lib/session';
import { identityApi } from '../api/identity.client';
import type { Credentials } from '../lib/account-schema';

/** TanStack Query giữ lại tham số của mutation thêm 5 phút, ở đây là mật khẩu: không cho giữ. */
const FORGET_PASSWORD = { gcTime: 0 };

export async function mergeGuestShopping(token: string) {
  await Promise.all([mergeGuestCart(token), mergeGuestWishlist(token)]);
}

export function useSignIn() {
  return useMutation({
    ...FORGET_PASSWORD,
    mutationFn: (credentials: Credentials) => signIn(credentials, mergeGuestShopping),
  });
}

/**
 * API đăng ký không đăng nhập luôn, nên gọi tiếp đăng nhập. Trả `false` khi tài khoản đã tạo mà đăng
 * nhập lỗi: không được báo là đăng ký hỏng, vì bấm lại sẽ gặp "email đã có tài khoản".
 */
export function useRegister() {
  return useMutation({
    ...FORGET_PASSWORD,
    mutationFn: async (credentials: Credentials): Promise<boolean> => {
      await identityApi.register(credentials);
      return signIn(credentials, mergeGuestShopping).then(
        () => true,
        () => false,
      );
    },
  });
}

/** Quên mật khẩu (AUTH-03). Chỉ có email: không cần quên tham số như hai mutation có mật khẩu. */
export function useForgotPassword() {
  return useMutation({ mutationFn: (email: string) => identityApi.forgotPassword(email) });
}

export function useResetPassword() {
  return useMutation({
    ...FORGET_PASSWORD,
    mutationFn: ({ token, password }: { token: string; password: string }) =>
      identityApi.resetPassword(token, password),
  });
}

/**
 * Đăng xuất xong thì tải lại cả trang thay vì chỉ xóa cache TanStack Query: Next còn giữ vài trang vừa
 * xem (ẩn) cùng form đang gõ dở, ví dụ địa chỉ ở checkout. Tải lại là quên sạch.
 */
export function useSignOut() {
  return useMutation({
    mutationFn: signOut,
    onSuccess: () => reloadAt(routes.home),
    onError: () => toast.error(t.account.signOutFailed),
  });
}
