import { connection } from 'next/server';
import { Suspense } from 'react';

import { t } from '@/shared/i18n';
import { getNewArrivals } from '../api/search.server';
import { NEW_ARRIVALS_COUNT } from '../lib/search-config';
import { ProductGrid, ProductGridSkeleton } from './product-grid';

const COLUMNS = 'sm:grid-cols-4';

export function NewArrivals() {
  return (
    <section aria-labelledby="new-arrivals" className="mx-auto max-w-7xl px-4 pb-12">
      <h2 id="new-arrivals" className="font-heading text-3xl font-bold uppercase">
        {t.home.newArrivals}
      </h2>
      <Suspense fallback={<ProductGridSkeleton count={NEW_ARRIVALS_COUNT} className={COLUMNS} />}>
        <NewArrivalsGrid />
      </Suspense>
    </section>
  );
}

async function NewArrivalsGrid() {
  // lấy khi có request (không lúc build: CI không có backend); kết quả cache ở getNewArrivals
  await connection();
  const cards = await getNewArrivals().catch((error: unknown) => {
    console.error('new arrivals unavailable', error);
    return null;
  });
  if (!cards) return <p className="mt-4 text-muted-foreground">{t.home.newArrivalsError}</p>;
  return <ProductGrid cards={cards} className={COLUMNS} />;
}
