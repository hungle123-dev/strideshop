import type { Metadata } from 'next';
import { Barlow_Condensed, Inter } from 'next/font/google';
import { siteUrl } from '@/shared/lib/site';
import { t } from '@/shared/i18n';
import { Toaster } from '@/shared/ui/sonner';
import { Providers } from './providers';
import './globals.css';

const sans = Inter({ variable: '--font-inter', subsets: ['latin', 'vietnamese'] });

// Chữ tiêu đề đậm, hẹp (docs/07 §9). Không dùng font của thương hiệu thật.
const heading = Barlow_Condensed({
  variable: '--font-barlow',
  subsets: ['latin', 'vietnamese'],
  weight: ['600', '700'],
});

export const metadata: Metadata = {
  // canonical, Open Graph cần URL tuyệt đối
  metadataBase: new URL(siteUrl()),
  title: { default: t.site.title, template: '%s | StrideShop' },
  description: t.site.description,
};

export default function RootLayout({ children }: LayoutProps<'/'>) {
  return (
    <html lang="vi" className={`${sans.variable} ${heading.variable} h-full antialiased`}>
      <body className="flex min-h-full flex-col">
        <Providers>{children}</Providers>
        <Toaster position="top-center" richColors />
      </body>
    </html>
  );
}
