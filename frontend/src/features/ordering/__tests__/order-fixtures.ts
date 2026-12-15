import type { OrderDetail, OrderStatus } from '../lib/types';

/** Dữ liệu dùng chung cho test trang nhập thẻ và trang xác nhận (không phải file test). */
export const ORDER_NUMBER = 'SS-2026-000123';

const vnd = (amount: number) => ({ amount, currency: 'VND' });

export function order(status: OrderStatus, paymentMethod: 'CARD' | 'COD' = 'CARD'): OrderDetail {
  return {
    orderNumber: ORDER_NUMBER,
    status,
    paymentMethod,
    email: 'guest@example.com',
    placedAt: '2026-12-12T10:00:00Z',
    shippingAddress: {
      fullName: 'Nguyen Van A',
      phone: '0901234567',
      line1: '1 Duong ABC',
      line2: '',
      ward: 'Phuong 1',
      district: '',
      province: 'Ha Noi',
    },
    lines: [
      {
        skuId: 'sku-1',
        productName: 'Evo Runner',
        colorName: 'Midnight Black',
        sizeLabel: '42',
        imageUrl: '',
        unitPrice: vnd(900000),
        quantity: 1,
        lineTotal: vnd(900000),
      },
    ],
    subtotal: vnd(900000),
    discount: vnd(0),
    shippingFee: vnd(30000),
    total: vnd(930000),
    statusHistory: [{ status: 'PENDING_PAYMENT', at: '2026-12-12T10:00:00Z' }],
    refundStatus: 'NONE',
  };
}

export const json = (data: unknown) => Response.json({ data });

export const problem = (status: number, code: string) =>
  Response.json(
    { status, code },
    { status, headers: { 'content-type': 'application/problem+json' } },
  );

/** Khoảng trắng trong tiền VND là NBSP: so chuỗi sau khi đổi về dấu cách thường. */
export const spaces = (s: string) => s.replace(/\s/g, ' ');
