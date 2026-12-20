import Image from 'next/image';
import Link from 'next/link';
import { WishlistButton } from '@/features/cart';
import { routes } from '@/shared/lib/routes';
import { PriceTag } from '@/shared/components/price-tag';
import { badgeLabel, lineLabel, t } from '@/shared/i18n';
import type { ProductCardData } from '../lib/types';

/**
 * Thẻ sản phẩm trên PLP (docs/07 §4, OBS-09..13): ảnh (rê chuột đổi sang ảnh 2 nếu có), tên, dòng
 * sản phẩm, giá, số màu, badge, "Hết hàng". Server Component: đổi ảnh bằng CSS, không cần JS.
 */
export function ProductCard({
  card,
  preload = false,
}: {
  card: ProductCardData;
  preload?: boolean;
}) {
  return (
    <div className="relative">
      <Link
        href={routes.product(card.productSlug, card.colorwayCode)}
        prefetch={false}
        className="group block"
        aria-label={card.name}
      >
        <div className="relative aspect-square overflow-hidden rounded-2xl bg-muted">
          {card.imageUrl && (
            <Image
              src={card.imageUrl}
              alt={card.name}
              fill
              sizes="(min-width: 1024px) 25vw, (min-width: 640px) 33vw, 50vw"
              preload={preload}
              fetchPriority={preload ? 'high' : undefined}
              className={
                card.hoverImageUrl
                  ? 'object-cover transition-opacity duration-300 group-hover:opacity-0'
                  : 'object-cover'
              }
            />
          )}
          {card.hoverImageUrl && (
            <Image
              src={card.hoverImageUrl}
              alt=""
              fill
              sizes="(min-width: 1024px) 25vw, (min-width: 640px) 33vw, 50vw"
              loading="lazy"
              fetchPriority="low"
              className="hidden object-cover opacity-0 transition-opacity duration-300 group-hover:opacity-100 [@media(hover:hover)]:block"
            />
          )}
          {card.badges.length > 0 && (
            <ul className="absolute top-3 right-12 left-3 flex flex-wrap gap-1">
              {card.badges.map((badge) => (
                <li
                  key={badge}
                  className="rounded-sm bg-background px-2.5 py-1 text-xs font-medium"
                >
                  {badgeLabel(badge)}
                </li>
              ))}
            </ul>
          )}
          {card.soldOut && (
            <span className="absolute bottom-3 left-3 rounded-sm bg-foreground px-2.5 py-1 text-xs font-medium text-background">
              {t.product.soldOut}
            </span>
          )}
        </div>
        <div className="mt-3 space-y-1">
          <h3 className="leading-snug font-semibold underline-offset-4 group-hover:underline">
            {card.name}
          </h3>
          <p className="text-sm text-muted-foreground">
            {[
              lineLabel(card.line),
              card.colorCount > 1 ? t.product.colorCount(card.colorCount) : null,
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
          <PriceTag price={card.price} />
        </div>
      </Link>
      <WishlistButton
        code={card.colorwayCode}
        name={card.name}
        className="absolute top-2 right-2 size-9 border-transparent"
      />
    </div>
  );
}
