/** Điều hướng danh mục trên Home (banner, lối vào): đổi ở đây, không sửa component. Admin cấu hình ở M5/M6. */

/** Danh mục mà nút ở banner dẫn tới. */
export const HERO_CATEGORY = 'men-shoes-running';

/** Ba lối vào danh mục: slug + màu nền; nhãn là tên danh mục từ API. */
export const CATEGORY_ENTRIES = [
  { slug: 'men', tone: 'bg-neutral-900 text-white' },
  { slug: 'women', tone: 'bg-brand text-brand-foreground' },
  { slug: 'kids', tone: 'bg-neutral-200 text-neutral-900' },
] as const;
