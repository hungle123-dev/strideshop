/**
 * Bộ lọc PLP ↔ query string của URL (WEB-04, FR-SRCH-04).
 *
 * URL là nguồn sự thật duy nhất của bộ lọc: trang server đọc `searchParams` → `parseFilters` →
 * gọi API; giao diện đổi bộ lọc thì tạo URL mới bằng `serializeFilters` rồi điều hướng. Nhờ vậy
 * chia sẻ link, F5, back/forward đều ra đúng kết quả mà không cần state nào khác.
 *
 * Ba tính chất cần giữ (có test):
 * 1. Đi rồi về giữ nguyên: `parseFilters(serializeFilters(f))` bằng `f`.
 * 2. Một bộ lọc chỉ có một URL (dạng chuẩn): thứ tự khóa cố định, giá trị sắp theo danh sách cho
 *    phép, bỏ giá trị mặc định. Cùng bộ lọc → cùng URL → cùng mục cache ở `searchProducts`.
 * 3. URL sửa tay hay link cũ có giá trị lạ thì bỏ giá trị đó, không làm vỡ trang (API sẽ trả 400
 *    nếu nhận giá trị lạ, nên phải lọc ở đây).
 */

export const GENDERS = ['men', 'women', 'kids', 'unisex'] as const;
export const LINES = ['performance', 'sportswear', 'originals'] as const;
export const SPORTS = ['running', 'training', 'lifestyle', 'football', 'basketball'] as const;
export const COLORS = [
  'black',
  'white',
  'grey',
  'blue',
  'red',
  'green',
  'yellow',
  'pink',
  'beige',
] as const;
// Danh sách tạm khớp dữ liệu seed (DevDataSeedService); đếm theo giá trị (facet) để M6.
export const SHOE_SIZES = ['39', '40', '40 2/3', '41 1/3', '42', '42 2/3', '43 1/3', '44'] as const;
export const APPAREL_SIZES = ['XS', 'S', 'M', 'L', 'XL', '2XL', '3XL', '4XL'] as const;
export const SIZES = [...SHOE_SIZES, ...APPAREL_SIZES] as const;
export const SORTS = ['newest', 'price_asc', 'price_desc', 'top_sellers'] as const;

export type Sort = (typeof SORTS)[number];

/** Các bộ lọc nhiều giá trị: trong một bộ lọc là OR, giữa các bộ lọc là AND (như API). */
export const MULTI_KEYS = ['gender', 'line', 'sport', 'color', 'size'] as const;
export type MultiKey = (typeof MULTI_KEYS)[number];

const ALLOWED: Record<MultiKey, readonly string[]> = {
  gender: GENDERS,
  line: LINES,
  sport: SPORTS,
  color: COLORS,
  size: SIZES,
};

export interface Filters {
  gender: string[];
  line: string[];
  sport: string[];
  color: string[];
  size: string[];
  /** Giá hiệu lực, đơn vị nhỏ nhất (VND = đồng). */
  priceMin?: number;
  priceMax?: number;
  onSale: boolean;
  sort: Sort;
  /** Đếm từ 1 như API. */
  page: number;
}

export const DEFAULT_SORT: Sort = 'newest';

export const EMPTY_FILTERS: Filters = {
  gender: [],
  line: [],
  sport: [],
  color: [],
  size: [],
  onSale: false,
  sort: DEFAULT_SORT,
  page: 1,
};

/** `searchParams` của Next (`Record`) hoặc `URLSearchParams` của trình duyệt. */
export type RawParams = URLSearchParams | Record<string, string | string[] | undefined>;

function getAll(params: RawParams, key: string): string[] {
  if (params instanceof URLSearchParams) return params.getAll(key);
  const value = params[key];
  if (value === undefined) return [];
  return Array.isArray(value) ? value : [value];
}

/**
 * Đọc một bộ lọc nhiều giá trị. Nhận cả hai dạng mà API nhận: lặp khóa (`color=black&color=red`)
 * và nối phẩy (`color=black,red`). Kết quả theo thứ tự của danh sách cho phép, không trùng.
 */
function parseMulti(params: RawParams, key: MultiKey): string[] {
  // so không phân biệt hoa thường, nhưng trả về đúng nhãn chuẩn ("XL", "40 2/3", "black")
  const normalize = (v: string) => v.trim().toLowerCase();
  const wanted = new Set(
    getAll(params, key)
      .flatMap((v) => v.split(','))
      .map(normalize),
  );
  return ALLOWED[key].filter((v) => wanted.has(normalize(v)));
}

/** Số nguyên không âm; còn lại (rỗng, chữ, số âm, số lẻ) là `undefined`. */
function parseAmount(params: RawParams, key: string): number | undefined {
  const raw = getAll(params, key)[0];
  if (raw === undefined || !/^\d{1,12}$/.test(raw.trim())) return undefined;
  return Number(raw);
}

export function parseFilters(params: RawParams): Filters {
  let priceMin = parseAmount(params, 'priceMin');
  let priceMax = parseAmount(params, 'priceMax');
  // min > max: hiểu là người dùng nhập ngược, đổi chỗ thay vì để API báo lỗi
  if (priceMin !== undefined && priceMax !== undefined && priceMin > priceMax) {
    [priceMin, priceMax] = [priceMax, priceMin];
  }
  const sort = getAll(params, 'sort')[0];
  const page = Number(getAll(params, 'page')[0]);

  return {
    gender: parseMulti(params, 'gender'),
    line: parseMulti(params, 'line'),
    sport: parseMulti(params, 'sport'),
    color: parseMulti(params, 'color'),
    size: parseMulti(params, 'size'),
    priceMin,
    priceMax,
    onSale: getAll(params, 'onSale')[0] === 'true',
    sort: (SORTS as readonly string[]).includes(sort) ? (sort as Sort) : DEFAULT_SORT,
    page: Number.isInteger(page) && page >= 1 ? page : 1,
  };
}

/**
 * Dạng chuẩn trên URL: khóa theo thứ tự cố định, nhiều giá trị nối phẩy, bỏ mặc định (không lọc,
 * `sort=newest`, `page=1`). Bộ lọc rỗng → chuỗi rỗng.
 */
export function serializeFilters(filters: Filters): URLSearchParams {
  const out = new URLSearchParams();
  for (const key of MULTI_KEYS) {
    if (filters[key].length > 0) out.set(key, filters[key].join(','));
  }
  if (filters.priceMin !== undefined) out.set('priceMin', String(filters.priceMin));
  if (filters.priceMax !== undefined) out.set('priceMax', String(filters.priceMax));
  if (filters.onSale) out.set('onSale', 'true');
  if (filters.sort !== DEFAULT_SORT) out.set('sort', filters.sort);
  if (filters.page > 1) out.set('page', String(filters.page));
  return out;
}

/** `?gender=men&…` hoặc chuỗi rỗng, để nối vào đường dẫn. */
export function filtersQuery(filters: Filters): string {
  const query = serializeFilters(filters).toString();
  return query ? `?${query}` : '';
}

/** Tham số gửi API: dạng chuẩn + danh mục + cỡ trang. */
export function toApiQuery(category: string, filters: Filters, pageSize: number): string {
  const params = serializeFilters(filters);
  params.set('category', category);
  params.set('page', String(filters.page));
  params.set('pageSize', String(pageSize));
  return params.toString();
}

/**
 * Đổi bộ lọc. Mọi thay đổi trừ `page` đưa về trang 1: tập kết quả đã khác, trang 7 cũ có thể không
 * còn tồn tại.
 */
export function updateFilters(filters: Filters, patch: Partial<Filters>): Filters {
  const next = { ...filters, ...patch };
  if (!('page' in patch)) next.page = 1;
  return next;
}

/** Bật/tắt một giá trị của bộ lọc nhiều giá trị (bấm checkbox). */
export function toggleFilter(filters: Filters, key: MultiKey, value: string): Filters {
  const current = filters[key];
  const selected = current.includes(value)
    ? current.filter((v) => v !== value)
    : [...current, value];
  // giữ thứ tự chuẩn để URL không phụ thuộc thứ tự bấm
  return updateFilters(filters, { [key]: ALLOWED[key].filter((v) => selected.includes(v)) });
}

/** "Xóa tất cả": bỏ mọi bộ lọc, giữ cách sắp xếp. */
export function clearFilters(filters: Filters): Filters {
  return { ...EMPTY_FILTERS, sort: filters.sort };
}

/** Số bộ lọc đang chọn (mỗi giá trị tính một; khoảng giá tính một). */
export function countActive(filters: Filters): number {
  const multi = MULTI_KEYS.reduce((n, key) => n + filters[key].length, 0);
  const price = filters.priceMin !== undefined || filters.priceMax !== undefined ? 1 : 0;
  return multi + price + (filters.onSale ? 1 : 0);
}
