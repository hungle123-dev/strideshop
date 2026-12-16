'use client';

import { Circle, CircleCheck } from 'lucide-react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { adminCatalogApi } from '../../api/admin-catalog.client';
import { useAdminStock } from '../../hooks/use-admin-products';
import { useEditProduct, useProductEditor } from '../../hooks/use-product-editor';
import { canPublish, publishChecks, type PublishCheck } from '../../lib/publish-checks';
import { Outcome } from './form-fields';

const p = t.staff.products;
const ORDER: PublishCheck[] = ['general', 'colorway', 'images', 'sizes', 'stock'];

/** Sản phẩm chưa bán: nói rõ còn thiếu gì, và nút bán nằm ngay dưới danh sách đó. */
export function PublishChecklist() {
  const { product } = useProductEditor();
  const stock = useAdminStock(product.id);
  const edit = useEditProduct();
  const checks = publishChecks(product, stock.data);
  const ready = canPublish(checks);

  return (
    <section aria-labelledby="checklist" className="space-y-4 panel">
      <div>
        <h2 id="checklist" className="text-lg font-semibold">
          {p.checklist}
        </h2>
        <p className="mt-1 text-sm text-muted-foreground">
          {ready ? p.checklistReady : p.checklistMissing}
        </p>
      </div>
      <ul className="space-y-2 text-sm">
        {ORDER.map((check) => {
          const done = checks[check];
          const Icon = done ? CircleCheck : Circle;
          return (
            <li key={check} className="flex gap-2.5">
              <Icon
                aria-hidden
                className={cn(
                  'size-5 shrink-0',
                  done ? 'text-emerald-700' : 'text-muted-foreground',
                )}
              />
              <span className={done ? undefined : 'font-medium'}>
                <span className="sr-only">{done ? p.checkDone : p.checkTodo} </span>
                {p.checks[check]}
              </span>
            </li>
          );
        })}
      </ul>
      <Button
        disabled={edit.busy || !ready}
        onClick={() => edit.run((version) => adminCatalogApi.publish(product.id, version))}
      >
        {p.publish}
      </Button>
      <Outcome error={edit.error} />
    </section>
  );
}
