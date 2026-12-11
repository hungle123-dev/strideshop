import { ArrowRight } from 'lucide-react';
import Link from 'next/link';
import { connection } from 'next/server';
import { Suspense } from 'react';
import { ProductCard } from '@/components/product/ProductCard';
import { newArrivals } from '@/lib/api/search';

const ENTRIES = [
  { slug: 'men', label: 'Nam', tone: 'bg-neutral-900 text-white' },
  { slug: 'women', label: 'Nữ', tone: 'bg-brand text-brand-foreground' },
  { slug: 'kids', label: 'Trẻ em', tone: 'bg-neutral-200 text-neutral-900' },
];

/**
 * Home (WEB-06): banner và lối vào danh mục là tĩnh (prerender lúc build); dải "Hàng mới" lấy khi
 * có request, cache 300 s như ISR ở docs/07 §1. Collection/announcement bar cấu hình được để M5/M6.
 */
export default function HomePage() {
  return (
    <>
      <section className="bg-neutral-950 text-white">
        <div className="mx-auto flex max-w-7xl flex-col items-start gap-6 px-4 py-20 sm:py-28">
          <p className="text-sm font-semibold tracking-widest text-brand uppercase">
            Bộ sưu tập mới
          </p>
          <h1 className="max-w-3xl font-heading text-5xl leading-none font-bold uppercase sm:text-7xl">
            Chạy xa hơn. Nhẹ hơn mỗi bước.
          </h1>
          <p className="max-w-xl text-neutral-300">
            Giày chạy bộ, giày tập và đồ thể thao cho nam, nữ và trẻ em.
          </p>
          <Link
            href="/men-shoes-running"
            className="inline-flex h-12 items-center gap-2 bg-white px-6 font-semibold text-neutral-950 hover:bg-neutral-200"
          >
            Mua giày chạy bộ <ArrowRight className="size-4" />
          </Link>
        </div>
      </section>

      <section aria-labelledby="entries" className="mx-auto max-w-7xl px-4 py-12">
        <h2 id="entries" className="sr-only">
          Mua theo nhóm
        </h2>
        <ul className="grid gap-3 sm:grid-cols-3">
          {ENTRIES.map((e) => (
            <li key={e.slug}>
              <Link
                href={`/${e.slug}`}
                className={`group flex aspect-[4/3] flex-col justify-end p-6 ${e.tone}`}
              >
                <span className="font-heading text-4xl font-bold uppercase">{e.label}</span>
                <span className="mt-1 inline-flex items-center gap-1 text-sm group-hover:underline">
                  Xem tất cả <ArrowRight className="size-4" />
                </span>
              </Link>
            </li>
          ))}
        </ul>
      </section>

      <section aria-labelledby="new-arrivals" className="mx-auto max-w-7xl px-4 pb-12">
        <h2 id="new-arrivals" className="font-heading text-3xl font-bold uppercase">
          Hàng mới
        </h2>
        <Suspense fallback={<CardsSkeleton />}>
          <NewArrivals />
        </Suspense>
      </section>
    </>
  );
}

async function NewArrivals() {
  // lấy khi có request (không lúc build: CI không có backend); kết quả cache ở newArrivals
  await connection();
  let cards;
  try {
    cards = await newArrivals();
  } catch (error) {
    console.error('new arrivals unavailable', error);
    return <p className="mt-4 text-muted-foreground">Chưa tải được sản phẩm mới.</p>;
  }
  return (
    <ul className="mt-4 grid grid-cols-2 gap-x-3 gap-y-8 sm:grid-cols-4">
      {cards.map((card) => (
        <li key={card.colorwayCode}>
          <ProductCard card={card} />
        </li>
      ))}
    </ul>
  );
}

function CardsSkeleton() {
  return (
    <ul className="mt-4 grid grid-cols-2 gap-x-3 gap-y-8 sm:grid-cols-4" aria-busy="true">
      {Array.from({ length: 8 }, (_, i) => (
        <li key={i} className="aspect-square animate-pulse bg-muted" />
      ))}
    </ul>
  );
}
