'use client';

import { useState } from 'react';
import { Button } from '@/components/ui/button';
import { useAddToCart } from '@/hooks/useCart';
import { useProductStock } from '@/hooks/useProductStock';
import type { ProductSize } from '@/lib/api/types';
import { SizeSelector } from './SizeSelector';

/**
 * Chọn size + "Thêm vào giỏ". Bắt buộc chọn size trước (FR-CART-02); size vừa hết hàng sau khi tải
 * lại tồn kho thì coi như chưa chọn. Thêm vào giỏ là optimistic (`useAddToCart`, CART-02).
 */
export function ProductPurchase({
  code,
  sizes: initialSizes,
}: {
  code: string;
  sizes: ProductSize[];
}) {
  const sizes = useProductStock(code, initialSizes);
  const addToCart = useAddToCart();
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
          addToCart.mutate({ skuId: selected, quantity: 1 });
        }}
      >
        {soldOut ? 'Hết hàng' : 'Thêm vào giỏ'}
      </Button>
    </div>
  );
}
