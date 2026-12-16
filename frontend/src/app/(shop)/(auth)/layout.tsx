import Image from 'next/image';
import { t } from '@/shared/i18n';

/** Khung chung của đăng nhập, đăng ký, quên và đặt lại mật khẩu: form bên trái, lợi ích bên phải. */
export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="shell grid gap-8 py-8 lg:grid-cols-2 lg:py-12">
      <div className="mx-auto w-full max-w-sm py-4 lg:py-12">{children}</div>
      <aside className="relative hidden min-h-[36rem] overflow-hidden rounded-3xl bg-muted p-10 lg:block">
        <p className="relative z-10 max-w-md section-title">{t.home.memberTitle}</p>
        <p className="relative z-10 mt-4 max-w-sm text-muted-foreground">{t.home.memberText}</p>
        <Image
          src="/home/hero.svg"
          alt=""
          width={480}
          height={480}
          className="absolute -right-6 -bottom-24 w-[95%]"
        />
      </aside>
    </div>
  );
}
