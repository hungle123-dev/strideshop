/** Tên ngắn cho các schema sinh từ OpenAPI (lib/api/schema.d.ts, `pnpm gen:api`). */
import type { components } from './schema';

type Schemas = components['schemas'];

export type Money = Schemas['MoneyView'];
export type CategoryNode = Schemas['CategoryNodeResponse'];
export type ProductCard = Schemas['ProductCardResponse'];
export type ProductDetail = Schemas['ProductDetailResponse'];
export type Price = Schemas['PriceResponse'];
export type ProductSize = Schemas['SizeResponse'];
export type ColorwaySummary = Schemas['ColorwaySummaryResponse'];
export type Cart = Schemas['CartResponse'];
export type CartLine = Schemas['CartLineResponse'];
export type CartCount = Schemas['CartCountResponse'];
