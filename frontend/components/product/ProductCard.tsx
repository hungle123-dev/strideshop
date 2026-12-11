import Image from 'next/image';
import Link from 'next/link';
import type { ProductCard as ProductCardData } from '@/lib/api/types';
import { badgeLabel } from './badges';
import { PriceTag } from './PriceTag';

/** Dòng sản phẩm hiện dưới tên; `OTHER` không hiện gì. */
const LINE_LABEL: Record<string, string> = {
  PERFORMANCE: 'Performance',
  SPORTSWEAR: 'Sportswear',
  ORIGINALS: 'Originals',
};

export const productHref = (card: { productSlug: string; colorwayCode: string }) =>
  `/p/${card.productSlug}/${card.colorwayCode}`;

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
    <Link href={productHref(card)} className="group block" aria-label={card.name}>
      <div className="relative aspect-square overflow-hidden bg-muted">
        {card.imageUrl && (
          <Image
            src={card.imageUrl}
            alt={card.name}
            fill
            sizes="(min-width: 1024px) 25vw, (min-width: 640px) 33vw, 50vw"
            preload={preload}
            fetchPriority={preload ? 'high' : undefined}
            className={card.hoverImageUrl ? 'transition-opacity group-hover:opacity-0' : undefined}
          />
        )}
        {card.hoverImageUrl && (
          <Image
            src={card.hoverImageUrl}
            alt=""
            fill
            sizes="(min-width: 1024px) 25vw, (min-width: 640px) 33vw, 50vw"
            className="opacity-0 transition-opacity group-hover:opacity-100"
          />
        )}
        {card.badges.length > 0 && (
          <ul className="absolute top-2 left-2 flex flex-wrap gap-1">
            {card.badges.map((badge) => (
              <li
                key={badge}
                className="bg-background px-1.5 py-0.5 text-xs font-semibold uppercase"
              >
                {badgeLabel(badge)}
              </li>
            ))}
          </ul>
        )}
        {card.soldOut && (
          <span className="absolute bottom-2 left-2 bg-foreground px-1.5 py-0.5 text-xs font-semibold text-background">
            Hết hàng
          </span>
        )}
      </div>
      <div className="mt-2 space-y-0.5 px-1">
        <PriceTag price={card.price} />
        <h3 className="leading-snug group-hover:underline">{card.name}</h3>
        <p className="text-sm text-muted-foreground">
          {[LINE_LABEL[card.line], card.colorCount > 1 ? `${card.colorCount} màu` : null]
            .filter(Boolean)
            .join(' · ')}
        </p>
      </div>
    </Link>
  );
}
