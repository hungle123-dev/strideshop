'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';
import { TextField } from '@/shared/components/text-field';
import { t } from '@/shared/i18n';
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/shared/ui/alert-dialog';
import { Button } from '@/shared/ui/button';
import { useAdjustStock } from '../../hooks/use-admin-products';
import { adminErrorMessage, availableIn, isUncertain } from '../../lib/admin-errors';
import type { AdminSku } from '../../lib/types';
import { SelectField } from './form-fields';

const p = t.staff.products;
const REASONS = ['RECEIVE', 'ADJUST'] as const;
const MAX_DELTA = 100_000;

/** Như `AdjustStockRequest` ở backend: nhập hàng thì chỉ tăng, điều chỉnh thì tăng hoặc giảm. */
const schema = z
  .object({
    reason: z.enum(REASONS),
    delta: z.string().trim(),
    note: z.string().trim().min(1, t.validation.required(p.note.toLowerCase())).max(500),
  })
  .superRefine(({ reason, delta }, ctx) => {
    const n = /^[+-]?\d+$/.test(delta) ? Number(delta) : 0;
    if (n === 0 || Math.abs(n) > MAX_DELTA || (reason === 'RECEIVE' && n < 0)) {
      ctx.addIssue({ code: 'custom', message: p.deltaInvalid[reason], path: ['delta'] });
    }
  });
const EMPTY: z.input<typeof schema> = { reason: 'RECEIVE', delta: '', note: '' };

/** Nhập thêm hoặc bớt tồn kho một size (ADM-03). Chỗ chống cộng hai lần ở `useAdjustStock`. */
export function StockDialog({ productId, sku }: { productId: string; sku: AdminSku }) {
  const [open, setOpen] = useState(false);
  const adjust = useAdjustStock(productId, sku.id);
  const form = useForm({ resolver: zodResolver(schema), defaultValues: EMPTY });
  const reason = useWatch({ control: form.control, name: 'reason' });
  const id = `stock-${sku.id}`;

  const submit = form.handleSubmit(({ delta, ...rest }) =>
    adjust.mutate({ ...rest, delta: Number(delta) }, { onSuccess: () => setOpen(false) }),
  );

  return (
    <AlertDialog
      open={open}
      onOpenChange={(next) => {
        if (adjust.isPending) return; // đang chờ trả lời: đóng thì không biết kết quả
        if (next) {
          form.reset(EMPTY);
          adjust.forget();
        }
        setOpen(next);
      }}
    >
      <AlertDialogTrigger asChild>
        <Button variant="outline" size="sm" aria-label={p.adjustSize(sku.sizeLabel)}>
          {p.adjust}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent
        aria-describedby={undefined}
        onOpenAutoFocus={(event) => {
          event.preventDefault();
          document.getElementById(`${id}-delta`)?.focus();
        }}
      >
        <AlertDialogTitle>{p.adjustSize(sku.sizeLabel)}</AlertDialogTitle>
        <FormProvider {...form}>
          <form noValidate onSubmit={(event) => void submit(event)} className="grid gap-4">
            <SelectField
              form={id}
              name="reason"
              label={p.reason}
              options={REASONS.map((value) => ({ value, label: p.reasons[value] }))}
            />
            <TextField
              form={id}
              name="delta"
              label={p.delta}
              hint={p.deltaHints[reason]}
              autoComplete="off"
            />
            <TextField form={id} name="note" label={p.note} maxLength={500} autoComplete="off" />
            {adjust.error && (
              <p role="alert" className="text-sm text-destructive">
                {messageOf(adjust.error)}
              </p>
            )}
            <AlertDialogFooter>
              <AlertDialogCancel type="button" disabled={adjust.isPending}>
                {p.keep}
              </AlertDialogCancel>
              <Button type="submit" disabled={adjust.isPending}>
                {adjust.isPending ? p.saving : p.confirmAdjust}
              </Button>
            </AlertDialogFooter>
          </form>
        </FormProvider>
      </AlertDialogContent>
    </AlertDialog>
  );
}

function messageOf(error: unknown): string {
  const available = availableIn(error);
  if (available !== undefined) return p.onlyAvailable(available);
  return isUncertain(error) ? p.adjustUncertain : adminErrorMessage(error);
}
