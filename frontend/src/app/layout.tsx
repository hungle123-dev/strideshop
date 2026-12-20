import type { Metadata } from 'next';
import { Be_Vietnam_Pro } from 'next/font/google';
import { siteUrl } from '@/shared/lib/site';
import { t } from '@/shared/i18n';
import { Toaster } from '@/shared/ui/sonner';
import { Providers } from './providers';
import './globals.css';

// Một họ chữ cho cả trang (docs/07 §9), vẽ riêng cho tiếng Việt: dấu rõ ở cỡ nhỏ.
const sans = Be_Vietnam_Pro({
  variable: '--font-body',
  subsets: ['latin', 'vietnamese'],
  preload: false,
  weight: ['400', '500', '600', '700'],
});

export const metadata: Metadata = {
  // canonical, Open Graph cần URL tuyệt đối
  metadataBase: new URL(siteUrl()),
  title: { default: t.site.title, template: '%s | StrideShop' },
  description: t.site.description,
};

export default function RootLayout({ children }: LayoutProps<'/'>) {
  return (
    <html lang="vi" className={`${sans.variable} h-full antialiased`}>
      <body className="flex min-h-full flex-col">
        <Providers>{children}</Providers>
        <Toaster position="top-center" richColors />
      </body>
    </html>
  );
}
