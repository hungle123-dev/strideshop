'use client';

import { useQuery } from '@tanstack/react-query';
import { Heart, PackageX } from 'lucide-react';
import Link from 'next/link';
import { useWishlist, WishlistButton } from '@/features/cart';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { cardsByCode } from '../api/search.client';
import { ProductCard } from './product-card';

const w = t.wishlist;

export function WishlistContents() {
  const { codes, failed, retry } = useWishlist();
  const cards = useQuery({
    queryKey: ['wishlist-cards', codes],
    enabled: !!codes?.length,
    queryFn: ({ signal }) => cardsByCode(codes ?? [], signal),
    staleTime: 0,
    gcTime: 0,
  });

  if (failed || cards.isError)
    return (
      <div role="alert" className="space-y-3">
        <p>{w.loadFailed}</p>
        <Button variant="outline" onClick={failed ? retry : () => void cards.refetch()}>
          {w.retry}
        </Button>
      </div>
    );
  if (!codes || (codes.length && !cards.data)) return <p role="status">{w.loading}</p>;
  if (!codes.length)
    return (
      <div className="flex flex-col items-center gap-4 rounded-3xl bg-muted px-6 py-20 text-center">
        <Heart aria-hidden className="size-12" strokeWidth={1.25} />
        <p className="text-lg font-semibold">{w.empty}</p>
        <p className="text-muted-foreground">{w.hint}</p>
        <Button asChild>
          <Link href={routes.search('')}>{w.browse}</Link>
        </Button>
      </div>
    );

  const byCode = new Map(cards.data?.map((card) => [card.colorwayCode, card]));
  return (
    <ul className="grid grid-cols-2 gap-x-4 gap-y-10 sm:grid-cols-3 lg:gap-x-6 xl:grid-cols-4">
      {codes.map((code) => {
        const card = byCode.get(code);
        return (
          <li key={code}>
            {card ? (
              <ProductCard card={card} />
            ) : (
              <div>
                <div className="relative flex aspect-square items-center justify-center rounded-2xl bg-muted">
                  <PackageX
                    aria-hidden
                    className="size-10 text-muted-foreground"
                    strokeWidth={1.25}
                  />
                  <WishlistButton
                    code={code}
                    name={w.unavailable}
                    className="absolute top-2 right-2 size-9"
                  />
                </div>
                <h3 className="mt-3 font-medium">{code}</h3>
                <p className="text-sm text-muted-foreground">{w.unavailable}</p>
              </div>
            )}
          </li>
        );
      })}
    </ul>
  );
}
