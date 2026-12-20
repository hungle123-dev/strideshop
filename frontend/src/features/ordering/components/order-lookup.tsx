'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { FormProvider, useForm } from 'react-hook-form';
import { TextField } from '@/shared/components/text-field';
import { t } from '@/shared/i18n';
import { EntryLayout } from '@/shared/components/entry-layout';
import { ApiError } from '@/shared/lib/api-client';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';
import { useOrderLookup } from '../hooks/use-orders';
import { orderLookupSchema, type OrderLookupValues } from '../lib/order-lookup-schema';
import type { OrderDetail } from '../lib/types';
import { StatusHistory } from './account-order';
import { OrderDetails, OrderFacts } from './order-details';
import { OrderProgress } from './order-progress';

const l = t.orders.lookup;
const linkClass = 'font-medium text-foreground underline underline-offset-4';

/**
 * Tra cứu đơn bằng mã và email lúc đặt (ORD-13, BD-15). Link trong email đơn hàng mở trang này với
 * `?number=` nên khách chỉ cần gõ email. Chỉ để xem: không có nút hủy hay trả tiền, hỏi gì thì
 * qua email hỗ trợ. Sai gì cũng chỉ một câu, như server.
 */
export function OrderLookup() {
  const number = useSearchParams().get('number') ?? '';
  const lookup = useOrderLookup();
  const form = useForm<OrderLookupValues>({
    resolver: zodResolver(orderLookupSchema),
    defaultValues: { orderNumber: number, email: '' },
  });

  if (lookup.isSuccess) {
    return (
      <div className="shell py-10">
        <LookedUpOrder
          order={lookup.data}
          onAnother={() => {
            form.reset({ orderNumber: '', email: '' });
            lookup.reset();
          }}
        />
      </div>
    );
  }

  return (
    <EntryLayout>
      <h1 className="mb-6 page-title">{l.title}</h1>
      <FormProvider {...form}>
        <form
          noValidate
          onChange={() => lookup.error && lookup.reset()}
          onSubmit={form.handleSubmit((values) => lookup.mutate(values))}
          className="space-y-4"
        >
          <p className="text-sm text-muted-foreground">{l.intro}</p>
          <TextField
            form="lookup"
            name="orderNumber"
            label={l.orderNumber}
            autoComplete="off"
            spellCheck={false}
            placeholder="SS-2026-000123"
            autoFocus={!number}
          />
          <TextField
            form="lookup"
            name="email"
            label={l.email}
            type="email"
            autoComplete="email"
            autoFocus={!!number}
          />
          {lookup.error && (
            <p role="alert" className="text-sm text-destructive">
              {lookupErrorMessage(lookup.error)}
            </p>
          )}
          <Button type="submit" size="lg" className="w-full" disabled={lookup.isPending}>
            {lookup.isPending ? l.searching : l.submit}
          </Button>
          <p className="text-center text-sm">
            <Link href={routes.login} className={linkClass}>
              {l.signInHint}
            </Link>
          </p>
        </form>
      </FormProvider>
    </EntryLayout>
  );
}

function LookedUpOrder({ order, onAnother }: { order: OrderDetail; onAnother: () => void }) {
  return (
    <div className="space-y-6">
      <h1 className="page-title">{l.title}</h1>
      <OrderProgress status={order.status} />
      <OrderFacts orderNumber={order.orderNumber} order={order} />
      {order.refundStatus === 'PENDING' && <p>{t.orders.refundPendingNote}</p>}
      {order.status === 'PENDING_PAYMENT' && <p>{t.orders.awaitingPayment}</p>}
      <StatusHistory steps={order.statusHistory} />
      <OrderDetails order={order} />
      <p className="text-sm text-muted-foreground">{l.maskedNote}</p>
      <p className="text-sm">
        {l.help}{' '}
        <a href={`mailto:${t.site.footer.supportEmail}`} className={linkClass}>
          {t.site.footer.supportEmail}
        </a>
        .
      </p>
      <Button type="button" variant="outline" className="w-full" onClick={onAnother}>
        {l.another}
      </Button>
    </div>
  );
}

function lookupErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 404) return l.notFound;
  if (error instanceof ApiError && error.status === 429) return l.tooMany;
  return l.error;
}
