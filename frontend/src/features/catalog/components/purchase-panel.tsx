'use client';

import { useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';
import { useAddToCart } from '@/features/cart';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { useProductStock } from '../hooks/use-product-stock';
import type { ProductSize } from '../lib/types';
import { SizeSelector } from './size-selector';

/**
 * Chọn size + "Thêm vào giỏ". Bắt buộc chọn size trước (FR-CART-02); size vừa hết hàng sau khi tải
 * lại tồn kho thì coi như chưa chọn. Thêm vào giỏ là optimistic (`useAddToCart`, CART-02).
 */
interface PanelProps {
  code: string;
  sizes: ProductSize[];
}

export function SoldOutLabel({ code, sizes }: PanelProps) {
  const current = useProductStock(code, sizes);
  return current.every((size) => size.availability === 'OUT') ? (
    <p role="status" className="mt-2 font-semibold text-sale">
      {t.product.soldOut}
    </p>
  ) : null;
}

/**
 * Đọc URL trong `Suspense` riêng: trang vẫn được dựng sẵn đầy đủ ở server, size mang sang từ màu
 * trước (U-13) chỉ được chọn sẵn khi trình duyệt chạy.
 */
export function PurchasePanel(props: PanelProps) {
  return (
    <Suspense fallback={<PanelView {...props} carried={null} />}>
      <PanelWithCarriedSize {...props} />
    </Suspense>
  );
}

function PanelWithCarriedSize(props: PanelProps) {
  return <PanelView {...props} carried={useSearchParams().get(SIZE_PARAM)} />;
}

function PanelView({
  code,
  sizes: initialSizes,
  carried,
}: PanelProps & { carried: string | null }) {
  const sizes = useProductStock(code, initialSizes);
  const addToCart = useAddToCart();
  // U-13: size đã chọn ở màu trước theo URL sang màu này, nếu màu này có size đó
  const [chosen, setChosen] = useState<string | null>(
    () => initialSizes.find((s) => s.label === carried)?.skuId ?? null,
  );
  const [missingSize, setMissingSize] = useState(false);
  const selected = sizes.some((s) => s.skuId === chosen && s.availability !== 'OUT')
    ? chosen
    : null;
  const soldOut = sizes.every((s) => s.availability === 'OUT');

  return (
    <div className="space-y-4">
      {sizes.some((size) => size.availability === 'LOW') && (
        <p role="status" className="text-sm font-medium text-amber-900">
          {t.product.lowStock}
        </p>
      )}
      <SizeSelector
        sizes={sizes}
        value={selected}
        onChange={(skuId) => {
          setChosen(skuId);
          setMissingSize(false);
          rememberSize(sizes.find((s) => s.skuId === skuId)?.label);
        }}
        invalid={missingSize}
      />
      <Button
        size="lg"
        className="h-14 w-full"
        disabled={soldOut || addToCart.isPending}
        onClick={() => {
          if (!selected) {
            setMissingSize(true);
            return;
          }
          addToCart.mutate({ skuId: selected, quantity: 1 });
        }}
      >
        {soldOut ? t.product.soldOut : t.productDetail.addToBag}
      </Button>
    </div>
  );
}

/** Tên tham số URL mang size đang chọn (REV-07, U-13), để đổi màu không mất size. */
export const SIZE_PARAM = 'size';

/**
 * Ghi size vào URL bằng History API: không tải lại trang, không hỏi server; `useSearchParams` của
 * Next tự thấy thay đổi, nên các ô màu cập nhật link theo.
 */
function rememberSize(label: string | undefined) {
  if (!label) return;
  const url = new URL(window.location.href);
  url.searchParams.set(SIZE_PARAM, label);
  window.history.replaceState(null, '', url);
}
