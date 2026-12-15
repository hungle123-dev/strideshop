'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { Eye, EyeOff } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useState } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { t } from '@/shared/i18n';
import { TextField } from '@/shared/components/text-field';
import { ApiError } from '@/shared/lib/api-client';
import { reloadAt } from '@/shared/lib/browser';
import { routes, withQuery } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useForgotPassword, useResetPassword } from '../hooks/use-auth';
import {
  forgotPasswordSchema,
  PASSWORD_MIN,
  resetPasswordSchema,
  type ResetPasswordValues,
} from '../lib/account-schema';
import { identityErrorMessage } from '../lib/identity-errors';

const a = t.account;
const linkClass = 'font-medium text-foreground underline underline-offset-4';

/**
 * Quên mật khẩu (AUTH-03). Gửi xong luôn hiện cùng một câu "nếu email có tài khoản…": server cũng
 * không nói, nên trang này không đoán được email nào có tài khoản.
 */
export function ForgotPasswordForm() {
  const forgot = useForgotPassword();
  const form = useForm<{ email: string }>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  });
  const send = form.handleSubmit(({ email }) => forgot.mutate(email));

  if (forgot.isSuccess) {
    return (
      <div className="space-y-4">
        <p role="status" className="text-sm">
          {a.linkSent(forgot.variables)}
        </p>
        <Button type="button" variant="outline" className="w-full" onClick={() => forgot.reset()}>
          {a.sendAgain}
        </Button>
        <BackToSignIn />
      </div>
    );
  }

  return (
    <FormProvider {...form}>
      <form noValidate onSubmit={send} className="space-y-4">
        <p className="text-sm text-muted-foreground">{a.forgotIntro}</p>
        <TextField form="forgot" name="email" label={a.email} type="email" autoComplete="email" />
        {forgot.error && (
          <p role="alert" className="text-sm text-destructive">
            {identityErrorMessage(forgot.error)}
          </p>
        )}
        <Button type="submit" size="lg" className="w-full" disabled={forgot.isPending}>
          {forgot.isPending ? a.sendingLink : a.sendLink}
        </Button>
        <BackToSignIn />
      </form>
    </FormProvider>
  );
}

/**
 * Đặt mật khẩu mới từ link trong email: `/reset-password#token=…`. Token nằm sau `#` nên không đi
 * lên server nào; đọc xong thì xóa khỏi thanh địa chỉ để không nằm lại trong lịch sử trình duyệt.
 */
export function ResetPasswordForm() {
  // undefined: chưa đọc (lần render trên server không có `location`); null: link thiếu token
  const [token, setToken] = useState<string | null | undefined>(undefined);
  useEffect(() => {
    const found = new URLSearchParams(window.location.hash.slice(1)).get('token');
    if (found) window.history.replaceState(null, '', window.location.pathname);
    // Đọc `location` chỉ làm được sau khi gắn vào trang, và chỉ một lần: token bị xóa khỏi URL ngay
    // sau đó, nên không đọc lại theo URL như `useSyncExternalStore` được.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setToken(found || null);
  }, []);

  if (token === undefined) return null;
  if (token === null) return <DeadLink message={a.resetNoToken} />;
  return <NewPasswordForm token={token} />;
}

function NewPasswordForm({ token }: { token: string }) {
  const reset = useResetPassword();
  const form = useForm<ResetPasswordValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { password: '', confirmPassword: '' },
  });
  const [visible, setVisible] = useState(false);
  const toggle = <PasswordToggle visible={visible} onToggle={() => setVisible(!visible)} />;

  if (reset.error instanceof ApiError && reset.error.code === 'RESET_TOKEN_INVALID') {
    return <DeadLink message={identityErrorMessage(reset.error)} />;
  }

  return (
    <FormProvider {...form}>
      <form
        noValidate
        onChange={() => reset.error && reset.reset()}
        onSubmit={form.handleSubmit(({ password }) => {
          setVisible(false);
          reset.mutate(
            { token, password },
            {
              // Tải lại cả trang, không chỉ chuyển trang: nếu tab này đang đăng nhập thì phiên đó
              // vừa bị hủy cùng mọi phiên khác, phải quên access token còn trong bộ nhớ.
              onSuccess: () => reloadAt(withQuery(routes.login, 'reset=1')),
              onError: (error) => {
                if (error instanceof ApiError && error.code === 'PASSWORD_TOO_COMMON') {
                  form.setError(
                    'password',
                    { message: identityErrorMessage(error) },
                    { shouldFocus: true },
                  );
                }
              },
            },
          );
        })}
        className="space-y-4"
      >
        <TextField
          form="reset"
          name="password"
          label={a.newPassword}
          type={visible ? 'text' : 'password'}
          autoComplete="new-password"
          hint={a.passwordHint(PASSWORD_MIN)}
          deps={['confirmPassword']}
          action={toggle}
        />
        <TextField
          form="reset"
          name="confirmPassword"
          label={a.confirmPassword}
          type={visible ? 'text' : 'password'}
          autoComplete="new-password"
          action={toggle}
        />
        {reset.error &&
          !(reset.error instanceof ApiError && reset.error.code === 'PASSWORD_TOO_COMMON') && (
            <p role="alert" className="text-sm text-destructive">
              {identityErrorMessage(reset.error)}
            </p>
          )}
        <Button
          type="submit"
          size="lg"
          className="w-full"
          disabled={reset.isPending || reset.isSuccess}
        >
          {reset.isPending || reset.isSuccess ? a.savingNewPassword : a.saveNewPassword}
        </Button>
      </form>
    </FormProvider>
  );
}

function DeadLink({ message }: { message: string }) {
  return (
    <div className="space-y-4">
      <p role="alert" className="text-sm text-destructive">
        {message}
      </p>
      <Button asChild size="lg" className="w-full">
        <Link href={routes.forgotPassword}>{a.askNewLink}</Link>
      </Button>
      <BackToSignIn />
    </div>
  );
}

function BackToSignIn() {
  return (
    <p className="text-center text-sm">
      <Link href={routes.login} className={linkClass}>
        {a.backToSignIn}
      </Link>
    </p>
  );
}

function PasswordToggle({ visible, onToggle }: { visible: boolean; onToggle: () => void }) {
  return (
    <button
      type="button"
      aria-label={visible ? a.hidePassword : a.showPassword}
      onClick={onToggle}
      className="flex size-9 items-center justify-center rounded-lg text-muted-foreground hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
    >
      {visible ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
    </button>
  );
}
