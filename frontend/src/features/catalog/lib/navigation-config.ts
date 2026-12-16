/** Điều hướng danh mục trên Home (banner, lối vào): đổi ở đây, không sửa component. Admin cấu hình ở M5/M6. */

/** Danh mục mà nút ở banner dẫn tới. */
export const HERO_CATEGORY = 'men-shoes-running';

/** Ba lối vào danh mục: slug + màu nền; nhãn là tên danh mục từ API, ảnh ở `public/home`. */
export const CATEGORY_ENTRIES = [{ slug: 'men' }, { slug: 'women' }, { slug: 'kids' }] as const;

/** Lối vào theo môn: khóa nhãn trong i18n (cũng là tên ảnh ở `public/home`) và danh mục. */
export const SPORT_ENTRIES = [
  { key: 'running', slug: 'men-shoes-running' },
  { key: 'training', slug: 'men-shoes-training' },
  { key: 'football', slug: 'men-shoes-football' },
  { key: 'basketball', slug: 'men-shoes-basketball' },
  { key: 'lifestyle', slug: 'men-shoes-lifestyle' },
  { key: 'clothing', slug: 'men-clothing' },
] as const;
