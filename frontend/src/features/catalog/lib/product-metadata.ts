import type { Metadata } from 'next';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { getProduct } from '../api/catalog.server';

/** Title, description, canonical, Open Graph của PDP; mã không có → rỗng (trang sẽ 404). */
export async function productMetadata(code: string): Promise<Metadata> {
  const product = await getProduct(code);
  if (!product) return {};
  const { colorway } = product;
  const title = `${product.name} — ${colorway.colorName}`;
  const description =
    product.description ?? t.productDetail.metaDescription(product.name, colorway.colorName);
  return {
    title,
    description,
    alternates: { canonical: routes.product(product.productSlug, colorway.code) },
    openGraph: { title, description, type: 'website', images: colorway.images.slice(0, 1) },
  };
}
