import type { Metadata } from 'next';
import { Barlow_Condensed, Inter } from 'next/font/google';
import { Toaster } from '@/components/ui/sonner';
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
  metadataBase: new URL(process.env.SITE_URL ?? 'http://localhost:3000'),
  title: { default: 'StrideShop — Giày và đồ thể thao', template: '%s | StrideShop' },
  description: 'Giày chạy bộ, giày tập, quần áo thể thao cho nam, nữ và trẻ em.',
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
