import type { Schemas } from '@/shared/lib/api-types';

export type FacetCounts = Schemas['FacetCountsResponse'];

/** Một thẻ trên PLP: read model của module `search` bên backend (ADR-0008). */
export type ProductCardData = Schemas['ProductCardResponse'];

/** Một gợi ý ở ô tìm kiếm (SRCH-03): sản phẩm kèm phối màu khớp chữ. */
export type ProductSuggestion = Schemas['ProductSuggestionResponse'];
