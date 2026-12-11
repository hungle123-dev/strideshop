/**
 * Schema sinh từ OpenAPI (`api-schema.d.ts`, `pnpm gen:api`). Mỗi feature đặt tên ngắn cho schema
 * của mình trong `features/<module>/lib/types.ts`; ở đây chỉ giữ phần dùng chung.
 */
import type { components } from './api-schema';

export type Schemas = components['schemas'];

/** Tiền: số nguyên đơn vị nhỏ nhất + mã tiền tệ (BD-05). */
export type Money = Schemas['MoneyView'];

/** Giá niêm yết / giá sale / % giảm của một colorway. */
export type Price = Schemas['PriceResponse'];
