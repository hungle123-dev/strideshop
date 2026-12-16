'use client';

import { useState } from 'react';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';
import { adminCatalogApi } from '../../api/admin-catalog.client';
import { useAdminStock } from '../../hooks/use-admin-products';
import { useEditProduct, useProductEditor } from '../../hooks/use-product-editor';
import { sizeOrderOf } from '../../lib/admin-product-schema';
import type { AdminColorway } from '../../lib/types';
import { LoadError, Outcome } from './form-fields';
import { StockDialog } from './stock-dialog';

const p = t.staff.products;
const HEADINGS = [p.size, p.onHand, p.reserved, p.available, p.status, p.actions];

/** Size của một phối màu kèm tồn kho. Ẩn size thì khách không chọn được, tồn kho giữ nguyên. */
export function ColorwaySizes({ colorway }: { colorway: AdminColorway }) {
  const { product } = useProductEditor();
  const edit = useEditProduct();
  const stock = useAdminStock(product.id);
  const stockOf = (skuId: string) => stock.data?.find((row) => row.skuId === skuId);

  return (
    <section className="space-y-3">
      <h4 className="font-semibold">{p.sizes}</h4>
      {colorway.skus.length === 0 ? (
        <p className="text-sm">{p.noSizes}</p>
      ) : (
        <div className="overflow-x-auto rounded-lg border">
          <table className="w-full min-w-2xl text-left text-sm">
            <thead className="bg-muted">
              <tr>
                {HEADINGS.map((heading) => (
                  <th key={heading} scope="col" className="px-3 py-2 font-medium">
                    {heading}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {colorway.skus.map((sku) => {
                const row = stockOf(sku.id);
                return (
                  <tr key={sku.id} className="border-t">
                    <th scope="row" className="px-3 py-2 font-semibold">
                      {sku.sizeLabel}
                      <span className="block text-xs font-normal text-muted-foreground">
                        {sku.code}
                      </span>
                    </th>
                    <td className="px-3 py-2">{row?.onHand ?? '–'}</td>
                    <td className="px-3 py-2">{row?.reserved ?? '–'}</td>
                    <td className="px-3 py-2 font-semibold">
                      {row?.available === 0 ? (
                        <span className="text-sale">{p.soldOut}</span>
                      ) : (
                        (row?.available ?? '–')
                      )}
                    </td>
                    <td className="px-3 py-2">{sku.hidden ? p.hidden : p.shown}</td>
                    <td className="px-3 py-2">
                      <div className="flex gap-2">
                        <StockDialog productId={product.id} sku={sku} onHand={row?.onHand} />
                        <Button
                          variant="ghost"
                          size="sm"
                          disabled={edit.busy}
                          aria-label={(sku.hidden ? p.showSize : p.hideSize)(sku.sizeLabel)}
                          onClick={() =>
                            edit.run((version) =>
                              adminCatalogApi.hideSku(sku.id, version, !sku.hidden),
                            )
                          }
                        >
                          {sku.hidden ? p.show : p.hide}
                        </Button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      <Outcome error={edit.error} />
      {stock.isError && <LoadError onRetry={() => void stock.refetch()} />}
      <AddSize colorway={colorway} />
    </section>
  );
}

const MAX_SIZE_ORDER = 1_000_000;

const NUMBER_SIZES = ['38', '39', '40', '41', '42', '43', '44', '45'];
const LETTER_SIZES = ['XS', 'S', 'M', 'L', 'XL', 'XXL'];

/** Size hay dùng mà màu này chưa có. Đã có size số (giày) thì không gợi ý size chữ, và ngược lại. */
function quickSizes(labels: string[]): string[] {
  const numbers = labels.some((label) => /^\d/.test(label));
  const letters = labels.some((label) => LETTER_SIZES.includes(label));
  return [
    ...(letters && !numbers ? [] : NUMBER_SIZES),
    ...(numbers && !letters ? [] : LETTER_SIZES),
  ].filter((size) => !labels.includes(size));
}

/**
 * Bấm một size hay dùng là thêm ngay; size khác thì gõ. Thứ tự đứng trên trang bán tự tính từ nhãn,
 * chỉ hỏi khi nhãn lạ.
 */
function AddSize({ colorway }: { colorway: AdminColorway }) {
  const add = useEditProduct();
  const [label, setLabel] = useState('');
  const [typedOrder, setTypedOrder] = useState<string>();
  const [problem, setProblem] = useState<string>();
  const knownOrder = sizeOrderOf(label);
  const askOrder = label.trim() !== '' && knownOrder === undefined;
  const order = askOrder ? (typedOrder ?? '') : String(knownOrder ?? '');
  const id = `size-${colorway.code}`;

  const submit = (event: React.FormEvent) => {
    event.preventDefault();
    const sizeLabel = label.trim();
    const refused = !sizeLabel
      ? t.validation.required(p.size.toLowerCase())
      : !/^\d+$/.test(order.trim())
        ? p.sizeOrderInvalid
        : Number(order) > MAX_SIZE_ORDER
          ? p.sizeOrderTooBig
          : undefined;
    setProblem(refused);
    if (refused) return;
    save(sizeLabel, Number(order));
  };
  const save = (sizeLabel: string, sizeOrder: number) =>
    add.run((version) => adminCatalogApi.addSku(colorway.id, { version, sizeLabel, sizeOrder }), {
      onSuccess: () => {
        setLabel('');
        setTypedOrder(undefined);
      },
    });

  return (
    <form noValidate onSubmit={submit} className="space-y-3">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <span className="text-muted-foreground">{p.quickSizes}</span>
        {quickSizes(colorway.skus.map(({ sizeLabel }) => sizeLabel)).map((size) => (
          <Button
            key={size}
            type="button"
            variant="outline"
            size="sm"
            disabled={add.busy}
            aria-label={p.quickSize(size)}
            onClick={() => save(size, sizeOrderOf(size) ?? 0)}
          >
            + {size}
          </Button>
        ))}
      </div>
      <div className="flex flex-wrap items-end gap-3">
        <div className="w-28 space-y-1.5">
          <Label htmlFor={id}>{p.otherSize}</Label>
          <Input
            id={id}
            value={label}
            maxLength={20}
            autoComplete="off"
            onChange={(event) => setLabel(event.target.value)}
          />
        </div>
        {askOrder && (
          <div className="w-28 space-y-1.5">
            <Label htmlFor={`${id}-order`}>{p.sizeOrder}</Label>
            <Input
              id={`${id}-order`}
              value={order}
              inputMode="numeric"
              autoComplete="off"
              aria-describedby={`${id}-hint`}
              onChange={(event) => setTypedOrder(event.target.value)}
            />
          </div>
        )}
        <Button type="submit" variant="outline" disabled={add.busy} className="admin:h-10">
          {add.saving ? p.saving : p.addSize}
        </Button>
      </div>
      {askOrder && (
        <p id={`${id}-hint`} className="text-xs text-muted-foreground">
          {p.sizeOrderHint}
        </p>
      )}
      {problem ? (
        <p role="alert" className="text-sm text-destructive">
          {problem}
        </p>
      ) : (
        <Outcome error={add.error} />
      )}
    </form>
  );
}
