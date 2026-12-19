import { z } from 'zod';
import { t } from '@/shared/i18n';
import { emailField } from '@/shared/lib/email-field';

/** Ô tra cứu đơn (ORD-13). Mã đơn khách có thể gõ chữ thường, có khoảng trắng: server tự chuẩn hóa. */
export const orderLookupSchema = z.object({
  orderNumber: z
    .string()
    .trim()
    .min(1, t.validation.required(t.orders.lookup.orderNumberRequired))
    .max(32, t.validation.tooLong(32)),
  email: emailField,
});

export type OrderLookupValues = z.infer<typeof orderLookupSchema>;
