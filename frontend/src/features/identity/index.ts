/** Feature identity: đăng ký, đăng nhập, menu tài khoản (WEB-12), chặn `/account` (WEB-13). Token nằm ở `shared/lib/session.ts`. */
export { AccountGate } from './components/account-gate';
export { AccountMenu } from './components/account-menu';
export { LoginForm, RegisterForm } from './components/auth-form';
export { SessionWatcher } from './components/session-watcher';
export { useSession } from './hooks/use-session';
