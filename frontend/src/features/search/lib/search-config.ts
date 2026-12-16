/**
 * Cấu hình tìm kiếm/PLP ở một chỗ (ADR-0009): giá trị lọc API chấp nhận, màu chấm, khoảng giá, cách sắp xếp,
 * cỡ trang. Nhãn hiển thị nằm ở `shared/i18n`. Giá trị lọc tạm khớp dữ liệu seed
 * (DevDataSeedService); khi API có facet (M6) thì lấy từ API thay cho danh sách này.
 */

/** Số thẻ mỗi trang PLP (bội của 2, 3, 4 cột). */
export const PAGE_SIZE = 24;

/** Số thẻ ở một dải sản phẩm (Home, gợi ý ở trang chi tiết). */
export const RAIL_COUNT = 4;

/** Số colorway lấy về cho một dải: mẫu nào cũng có vài màu, lấy dư để gộp lại vẫn đủ thẻ. */
export const RAIL_FETCH_SIZE = 24;

/** Cỡ trang lớn nhất API chấp nhận (UIPageRequestInput kẹp ở 96), dùng khi duyệt hết cho sitemap. */
export const MAX_PAGE_SIZE = 96;

export const FACET_VALUES = {
  gender: ['men', 'women', 'kids', 'unisex'],
  line: ['performance', 'sportswear', 'heritage'],
  sport: ['running', 'training', 'lifestyle', 'football', 'basketball'],
  color: ['black', 'white', 'grey', 'blue', 'red', 'green', 'yellow', 'pink', 'beige'],
  shoeSize: ['39', '40', '40 2/3', '41 1/3', '42', '42 2/3', '43 1/3', '44'],
  apparelSize: ['XS', 'S', 'M', 'L', 'XL', '2XL', '3XL', '4XL'],
} as const;

/** Màu chấm cạnh tên màu trong bộ lọc. */
export const COLOR_SWATCH: Record<string, string> = {
  black: '#1c1c1c',
  white: '#ffffff',
  grey: '#8b9099',
  blue: '#1f3f8f',
  red: '#d12b2b',
  green: '#5f9e12',
  yellow: '#f2c418',
  pink: '#f07ab4',
  beige: '#d8c4a2',
};

/** Khoảng giá chọn sẵn, đơn vị nhỏ nhất (VND = đồng); `key` là khóa nhãn trong i18n. */
export const PRICE_RANGES: { key: string; min?: number; max?: number }[] = [
  { key: 'under1m', max: 999_999 },
  { key: '1m-2m', min: 1_000_000, max: 1_999_999 },
  { key: '2m-3m', min: 2_000_000, max: 2_999_999 },
  { key: '3m-5m', min: 3_000_000, max: 4_999_999 },
  { key: 'over5m', min: 5_000_000 },
];

/** Tiền tệ của khoảng giá tự nhập (chỉ bán VND ở MVP). */
export const PRICE_CURRENCY = 'VND';

export const SORTS = ['newest', 'price_asc', 'price_desc', 'top_sellers'] as const;
export const DEFAULT_SORT = 'newest';
