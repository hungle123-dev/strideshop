import Image from 'next/image';
import { t } from '@/shared/i18n';

/** Khung chung của đăng nhập, đăng ký, quên và đặt lại mật khẩu: ảnh bên trái, form bên phải. */
export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="shell grid gap-8 py-8 lg:grid-cols-2 lg:py-12">
      <div className="mx-auto w-full max-w-sm py-4 lg:py-12">{children}</div>
      <aside className="relative hidden min-h-[36rem] bg-ink p-10 text-white after:absolute after:inset-0 after:bg-linear-to-t after:from-black/80 after:to-transparent lg:order-first lg:flex lg:flex-col lg:justify-end">
        <p className="relative z-10 max-w-md section-title">{t.home.memberTitle}</p>
        <p className="relative z-10 mt-4 max-w-sm text-white">{t.home.memberText}</p>
        <Image
          src="/home/women.webp"
          alt=""
          fill
          sizes="50vw"
          className="object-cover object-top"
        />
      </aside>
    </div>
  );
}
