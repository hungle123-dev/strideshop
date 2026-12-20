import type { Metadata } from 'next';
import { WishlistContents } from '@/features/search';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.wishlist.title, robots: { index: false } };

export default function WishlistPage() {
  return (
    <div className="shell py-8">
      <h1 className="mb-8 page-title">{t.wishlist.title}</h1>
      <WishlistContents />
    </div>
  );
}
