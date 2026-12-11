import type { Metadata } from 'next';
import { findCategory, trailTitle } from '@/features/catalog';
import { getCategoryTree } from '@/features/catalog/server';
import { t } from '@/shared/i18n';
import { parseFilters, type RawParams } from './filters';
import { canonicalHref } from './listing-urls';

/** Title, description, canonical của PLP; danh mục không có → metadata rỗng (trang sẽ 404). */
export async function listingMetadata(
  category: string,
  searchParams: RawParams,
): Promise<Metadata> {
  const trail = findCategory(await getCategoryTree(), category);
  if (!trail) return {};
  const { page } = parseFilters(searchParams);
  const title = trailTitle(trail);
  return {
    title: t.listing.title(title, page),
    description: t.listing.metaDescription(title),
    alternates: { canonical: canonicalHref(category, page) },
  };
}
