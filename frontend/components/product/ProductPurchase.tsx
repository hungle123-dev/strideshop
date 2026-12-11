'use client';

import { useState } from 'react';
import { Button } from '@/components/ui/button';
import { useProductStock } from '@/hooks/useProductStock';
import type { ProductSize } from '@/lib/api/types';
import { SizeSelector } from './SizeSelector';

/**
 * Chọn size + "Thêm vào giỏ". Bắt buộc chọn size trước (FR-CART-02); size vừa hết hàng sau khi tải
 * lại tồn kho thì coi như chưa chọn. Gọi API giỏ ở CART-02 qua `onAdd`.
 */
export function ProductPurchase({
  code,
  sizes: initialSizes,
  onAdd,
}: {
  code: string;
  sizes: ProductSize[];
  onAdd?: (skuId: string) => void;
}) {
  const sizes = useProductStock(code, initialSizes);
  const [chosen, setChosen] = useState<string | null>(null);
  const [missingSize, setMissingSize] = useState(false);
  const selected = sizes.some((s) => s.skuId === chosen && s.availability !== 'OUT')
    ? chosen
    : null;
  const soldOut = sizes.every((s) => s.availability === 'OUT');

  return (
    <div className="space-y-4">
      <SizeSelector
        sizes={sizes}
        value={selected}
        onChange={(skuId) => {
          setChosen(skuId);
          setMissingSize(false);
        }}
        invalid={missingSize}
      />
      <Button
        size="lg"
        className="h-12 w-full text-base"
        disabled={soldOut}
        onClick={() => {
          if (!selected) {
            setMissingSize(true);
            return;
          }
          onAdd?.(selected);
        }}
      >
        {soldOut ? 'Hết hàng' : 'Thêm vào giỏ'}
      </Button>
    </div>
  );
}
