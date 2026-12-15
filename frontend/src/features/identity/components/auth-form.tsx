'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { Eye, EyeOff } from 'lucide-react';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { useEffect, useState } from 'react';
import { FormProvider, useForm, type UseFormSetError } from 'react-hook-form';
import { toast } from 'sonner';
import { t } from '@/shared/i18n';
import { TextField } from '@/shared/components/text-field';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useRegister, useSignIn } from '../hooks/use-auth';
import { useSession } from '../hooks/use-session';
import {
  loginSchema,
  PASSWORD_MIN,
  registerSchema,
  type AuthValues,
  type Credentials,
} from '../lib/account-schema';
import {
  identityErrorMessage,
  loginErrorMessage,
  registerErrorField,
} from '../lib/identity-errors';
import { authLink, safeNext } from '../lib/next-path';

const a = t.account;

export function LoginForm() {
  const signIn = useSignIn();
  // vừa đặt lại mật khẩu xong (AUTH-03): trang đặt lại chuyển sang đây với `?reset=1`
  const passwordChanged = useSearchParams().get('reset') === '1';
  return (
    <AuthForm
      id="login"
      schema={loginSchema}
      onSubmit={(credentials) => signIn.mutate(credentials)}
      isPending={signIn.isPending}
      error={signIn.error && loginErrorMessage(signIn.error)}
      forgetResult={signIn.reset}
      submit={a.signIn}
      submitting={a.signingIn}
      password={{ autoComplete: 'current-password' }}
      other={{ question: a.noAccount, label: a.register, page: routes.register }}
      notice={passwordChanged ? a.passwordChanged : null}
      belowPassword={
        <p className="text-right text-sm">
          <Link
            href={routes.forgotPassword}
            className="text-muted-foreground underline underline-offset-4 hover:text-foreground"
          >
            {a.forgotPassword}
          </Link>
        </p>
      }
    />
  );
}

export function RegisterForm() {
  const register = useRegister();
  const router = useRouter();
  const next = safeNext(useSearchParams().get('next'));
  return (
    <AuthForm
      id="register"
      schema={registerSchema}
      onSubmit={(credentials, setError) =>
        register.mutate(credentials, {
          onSuccess: (signedIn) => {
            if (signedIn) return;
            toast.error(a.createdSignInFailed);
            router.replace(authLink(routes.login, next));
          },
          onError: (error) => {
            const field = registerErrorField(error);
            if (!field) return;
            setError(field, { message: identityErrorMessage(error) }, { shouldFocus: true });
          },
        })
      }
      isPending={register.isPending}
      error={
        register.error && !registerErrorField(register.error)
          ? identityErrorMessage(register.error)
          : null
      }
      forgetResult={register.reset}
      submit={a.register}
      submitting={a.registering}
      password={{
        autoComplete: 'new-password',
        hint: a.passwordHint(PASSWORD_MIN),
        confirm: true,
      }}
      other={{ question: a.hasAccount, label: a.signIn, page: routes.login }}
    />
  );
}

/** Phần chung của hai form: email, mật khẩu, lỗi, link sang form kia, và rời trang khi đã đăng nhập. */
function AuthForm({
  id,
  schema,
  onSubmit,
  isPending,
  error,
  forgetResult,
  submit,
  submitting,
  password,
  other,
  notice = null,
  belowPassword = null,
}: {
  id: string;
  schema: typeof loginSchema | typeof registerSchema;
  /** `setError`: lỗi từ server thuộc về một ô nào đó. */
  onSubmit: (credentials: Credentials, setError: UseFormSetError<AuthValues>) => void;
  isPending: boolean;
  /** Lỗi chung của cả form, hiện trên nút gửi. */
  error: string | null;
  forgetResult: () => void;
  submit: string;
  submitting: string;
  password: { autoComplete: string; hint?: string; confirm?: boolean };
  other: { question: string; label: string; page: '/login' | '/register' };
  /** Thông báo (không phải lỗi) ở đầu form. */
  notice?: string | null;
  /** Ngay dưới các ô mật khẩu, ví dụ link quên mật khẩu. */
  belowPassword?: React.ReactNode;
}) {
  const router = useRouter();
  const session = useSession();
  const next = safeNext(useSearchParams().get('next'));
  const form = useForm<AuthValues>({
    resolver: zodResolver(schema),
    defaultValues: { email: '', password: '', confirmPassword: '' },
  });
  // Dùng chung cho hai ô, nút ở ô nào cũng được: hiện cả hai cùng lúc mới so được bằng mắt.
  const [visible, setVisible] = useState(false);
  const passwordType = visible ? 'text' : 'password';
  const toggle = (
    <button
      type="button"
      aria-label={visible ? a.hidePassword : a.showPassword}
      onClick={() => setVisible(!visible)}
      className="flex size-9 items-center justify-center rounded-lg text-muted-foreground hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
    >
      {visible ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
    </button>
  );

  // Một chỗ lo mọi đường: vừa đăng nhập xong, đã đăng nhập từ trước, hay tab khác vừa đăng nhập.
  const signedIn = session.status === 'signed-in';
  useEffect(() => {
    if (signedIn) router.replace(next);
  }, [signedIn, next, router]);

  // Rời trang thì Next chỉ ẩn nó đi (Activity), mọi ô còn nguyên chữ: phải tự xóa mật khẩu và lỗi cũ.
  useEffect(
    () => () => {
      form.resetField('password');
      form.resetField('confirmPassword');
      form.clearErrors();
      setVisible(false);
      forgetResult();
    },
    [form, forgetResult],
  );

  return (
    <FormProvider {...form}>
      <form
        noValidate
        onChange={() => error && forgetResult()} // đang sửa lại thì lỗi cũ không còn đúng
        onSubmit={form.handleSubmit(({ email, password }) => {
          // gửi lúc ô đang là chữ thường thì trình duyệt có thể nhớ mật khẩu vào gợi ý nhập
          setVisible(false);
          onSubmit({ email, password }, form.setError);
        })}
        className="space-y-4"
      >
        {notice && (
          <p role="status" className="rounded-lg bg-muted p-3 text-sm">
            {notice}
          </p>
        )}
        <TextField form={id} name="email" label={a.email} type="email" autoComplete="email" />
        <TextField
          form={id}
          name="password"
          label={a.password}
          type={passwordType}
          autoComplete={password.autoComplete}
          hint={password.hint}
          deps={password.confirm ? ['confirmPassword'] : undefined}
          action={toggle}
        />
        {password.confirm && (
          <TextField
            form={id}
            name="confirmPassword"
            label={a.confirmPassword}
            type={passwordType}
            autoComplete={password.autoComplete}
            action={toggle}
          />
        )}
        {belowPassword}
        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
        <Button type="submit" size="lg" className="w-full" disabled={isPending || signedIn}>
          {isPending ? submitting : submit}
        </Button>
        <p className="text-center text-sm text-muted-foreground">
          {other.question}{' '}
          <Link
            href={authLink(other.page, next)}
            className="font-medium text-foreground underline underline-offset-4"
          >
            {other.label}
          </Link>
        </p>
      </form>
    </FormProvider>
  );
}
