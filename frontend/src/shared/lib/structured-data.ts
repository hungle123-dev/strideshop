/**
 * JSON-LD (schema.org) dùng chung (WEB-07, docs/07 §6). Hàm thuần: nhận URL gốc + dữ liệu, trả
 * object để `<JsonLd>` in ra. JSON-LD sản phẩm ở `features/catalog`.
 */
import { t } from '@/shared/i18n';

/** Breadcrumb: Trang chủ › các mục (đường dẫn tương đối, nối với `base`). */
export function breadcrumbJsonLd(base: string, items: { label: string; href: string }[]) {
  const all = [{ label: t.site.home, href: '/' }, ...items];
  return {
    '@context': 'https://schema.org',
    '@type': 'BreadcrumbList',
    itemListElement: all.map((item, i) => ({
      '@type': 'ListItem',
      position: i + 1,
      name: item.label,
      item: `${base}${item.href}`,
    })),
  };
}
