import { cacheLife, cacheTag } from 'next/cache';
import { apiData } from './api-client';
import type { Schemas } from './api-types';
import { formatMoney } from './money';

export type ShippingPolicy = Schemas['ShippingPolicyResponse'];

/**
 * Phí giao hàng và mức miễn phí (REV-07, U-12): đọc từ server, nơi tính tiền thật, thay vì chép
 * con số sang web. Cache 300 s như cây danh mục: chỉ đổi khi deploy lại với cấu hình mới.
 */
export async function getShippingPolicy(): Promise<ShippingPolicy> {
  'use cache';
  cacheLife({ stale: 60, revalidate: 300, expire: 3600 });
  cacheTag('shipping-policy');
  return apiData<ShippingPolicy>('/checkout/shipping-policy');
}

/**
 * Hai con số đã định dạng, hoặc `null` khi server chưa trả lời: chỗ hiển thị chỉ để giới thiệu
 * (dải thông báo, footer) nói câu không có số, thay vì làm hỏng cả trang.
 */
export async function shippingTerms(): Promise<{ fee: string; freeFrom: string } | null> {
  try {
    const policy = await getShippingPolicy();
    return { fee: formatMoney(policy.flatFee), freeFrom: formatMoney(policy.freeThreshold) };
  } catch {
    return null;
  }
}
