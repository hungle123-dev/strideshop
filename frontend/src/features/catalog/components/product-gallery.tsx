'use client';

import Image from 'next/image';
import { useState } from 'react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';

/**
 * Ảnh sản phẩm: ảnh lớn + hàng ảnh nhỏ. Nút trước/sau và phím mũi tên trái/phải khi khung ảnh
 * đang được focus (docs/07 §8).
 */
export function ProductGallery({ images, alt }: { images: string[]; alt: string }) {
  const [index, setIndex] = useState(0);
  if (images.length === 0) return <div className="aspect-square bg-muted" />;
  const go = (step: number) => setIndex((i) => (i + step + images.length) % images.length);

  return (
    <div>
      <div
        role="region"
        aria-roledescription="carousel"
        aria-label={t.productDetail.gallery(alt)}
        tabIndex={0}
        onKeyDown={(e) => {
          if (e.key === 'ArrowRight') go(1);
          if (e.key === 'ArrowLeft') go(-1);
        }}
        className="relative aspect-square overflow-hidden bg-muted outline-none focus-visible:ring-2 focus-visible:ring-ring"
      >
        <Image
          src={images[index]}
          alt={t.productDetail.imageAlt(alt, index + 1, images.length)}
          fill
          sizes="(min-width: 1024px) 60vw, 100vw"
          preload={index === 0}
          fetchPriority="high"
        />
        {images.length > 1 && (
          <>
            <button
              type="button"
              onClick={() => go(-1)}
              aria-label={t.productDetail.previousImage}
              className="absolute top-1/2 left-2 size-10 -translate-y-1/2 rounded-full bg-background/80 hover:bg-background"
            >
              ‹
            </button>
            <button
              type="button"
              onClick={() => go(1)}
              aria-label={t.productDetail.nextImage}
              className="absolute top-1/2 right-2 size-10 -translate-y-1/2 rounded-full bg-background/80 hover:bg-background"
            >
              ›
            </button>
          </>
        )}
      </div>
      {images.length > 1 && (
        <ul className="mt-2 grid grid-cols-5 gap-2">
          {images.map((src, i) => (
            <li key={src}>
              <button
                type="button"
                onClick={() => setIndex(i)}
                aria-label={t.productDetail.viewImage(i + 1)}
                aria-current={i === index || undefined}
                className={cn(
                  'relative block aspect-square w-full overflow-hidden bg-muted',
                  i === index && 'ring-2 ring-foreground',
                )}
              >
                <Image src={src} alt="" fill sizes="10vw" />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
