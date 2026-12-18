/** Feature identity: đăng ký, đăng nhập, menu tài khoản (WEB-12), chặn `/account` (WEB-13) và `/admin` (WEB-16), quên mật khẩu (AUTH-03). Token nằm ở `shared/lib/session.ts`. */
export { AccountGate } from './components/account-gate';
export { AccountMenu } from './components/account-menu';
export { AccountNav } from './components/account-nav';
export { LoginForm, RegisterForm } from './components/auth-form';
export { ForgotPasswordForm, ResetPasswordForm } from './components/password-reset-forms';
export { SessionWatcher } from './components/session-watcher';
export { AdminGate, StaffGate } from './components/staff-gate';
export { StaffNav } from './components/staff-nav';
export { authLink } from './lib/next-path';
export { useSession } from './hooks/use-session';
