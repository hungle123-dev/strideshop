import { connection } from 'next/server';
import { Suspense } from 'react';
import { t } from '@/shared/i18n';
import { getRail, type RailQuery } from '../api/search.server';
import { RAIL_COUNT } from '../lib/search-config';
import { ProductGrid, ProductGridSkeleton } from './product-grid';

const COLUMNS = 'lg:grid-cols-4';

/** Dải sản phẩm ở Home và cuối trang chi tiết: mỗi mẫu một thẻ, dù mẫu có nhiều màu. */
export function ProductRail({
  id,
  title,
  query,
  exclude,
}: {
  id: string;
  title: string;
  query: RailQuery;
  /** Slug của mẫu đang xem, không gợi ý lại chính nó. */
  exclude?: string;
}) {
  return (
    <section aria-labelledby={id} className="shell pt-10 md:pt-16">
      <h2 id={id} className="scroll-mt-24 section-title">
        {title}
      </h2>
      <Suspense fallback={<ProductGridSkeleton count={RAIL_COUNT} className={COLUMNS} />}>
        <RailGrid query={query} exclude={exclude} />
      </Suspense>
    </section>
  );
}

async function RailGrid({ query, exclude }: { query: RailQuery; exclude?: string }) {
  // lấy khi có request (không lúc build: CI không có backend); kết quả cache ở getRail
  await connection();
  const cards = await getRail(query).catch((error: unknown) => {
    console.error('product rail unavailable', error);
    return null;
  });
  if (!cards) return <p className="mt-4 text-muted-foreground">{t.home.railError}</p>;
  return (
    <ProductGrid
      cards={cards.filter((card) => card.productSlug !== exclude).slice(0, RAIL_COUNT)}
      className={COLUMNS}
    />
  );
}
