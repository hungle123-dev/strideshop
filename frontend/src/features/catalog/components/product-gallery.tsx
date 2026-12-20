'use client';

import { ChevronLeft, ChevronRight } from 'lucide-react';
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
  if (images.length === 0) return <div className="aspect-square rounded-3xl bg-muted" />;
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
        className="group relative aspect-square w-full min-w-0 overflow-hidden bg-muted outline-none focus-visible:ring-2 focus-visible:ring-ring lg:aspect-[6/5]"
      >
        <Image
          src={images[index]}
          className="object-contain"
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
              className="absolute top-1/2 left-3 size-11 -translate-y-1/2 rounded-full bg-background/80 hover:bg-background lg:opacity-0 lg:group-focus-within:opacity-100 lg:group-hover:opacity-100"
            >
              <ChevronLeft className="mx-auto size-5" />
            </button>
            <button
              type="button"
              onClick={() => go(1)}
              aria-label={t.productDetail.nextImage}
              className="absolute top-1/2 right-3 size-11 -translate-y-1/2 rounded-full bg-background/80 hover:bg-background lg:opacity-0 lg:group-focus-within:opacity-100 lg:group-hover:opacity-100"
            >
              <ChevronRight className="mx-auto size-5" />
            </button>
          </>
        )}
      </div>
      {images.length > 1 && (
        <ul className="mt-2 grid grid-cols-5 gap-2 lg:grid-cols-2">
          {images.map((src, i) => (
            <li key={src}>
              <button
                type="button"
                onClick={() => setIndex(i)}
                aria-label={t.productDetail.viewImage(i + 1)}
                aria-current={i === index || undefined}
                className={cn(
                  'relative block aspect-square w-full overflow-hidden rounded-xl bg-muted',
                  i === index && 'ring-2 ring-foreground',
                )}
              >
                <Image src={src} alt="" fill sizes="(min-width: 1024px) 26vw, 18vw" />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
