import type { MultiKey, Sort } from '@/lib/filters';

export const FILTER_TITLE: Record<MultiKey, string> = {
  gender: 'Giới tính',
  line: 'Dòng sản phẩm',
  sport: 'Môn thể thao',
  color: 'Màu',
  size: 'Size',
};

const VALUE_LABEL: Partial<Record<MultiKey, Record<string, string>>> = {
  gender: { men: 'Nam', women: 'Nữ', kids: 'Trẻ em', unisex: 'Unisex' },
  line: { performance: 'Performance', sportswear: 'Sportswear', originals: 'Originals' },
  sport: {
    running: 'Chạy bộ',
    training: 'Tập luyện',
    lifestyle: 'Lifestyle',
    football: 'Bóng đá',
    basketball: 'Bóng rổ',
  },
  color: {
    black: 'Đen',
    white: 'Trắng',
    grey: 'Xám',
    blue: 'Xanh dương',
    red: 'Đỏ',
    green: 'Xanh lá',
    yellow: 'Vàng',
    pink: 'Hồng',
    beige: 'Be',
  },
};

export const valueLabel = (key: MultiKey, value: string) => VALUE_LABEL[key]?.[value] ?? value;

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

export const SORT_LABEL: Record<Sort, string> = {
  newest: 'Mới nhất',
  price_asc: 'Giá thấp → cao',
  price_desc: 'Giá cao → thấp',
  top_sellers: 'Bán chạy',
};

/** Khoảng giá chọn sẵn (VND). */
export const PRICE_RANGES: { label: string; min?: number; max?: number }[] = [
  { label: 'Dưới 1 triệu', max: 999_999 },
  { label: '1 – 2 triệu', min: 1_000_000, max: 1_999_999 },
  { label: '2 – 3 triệu', min: 2_000_000, max: 2_999_999 },
  { label: '3 – 5 triệu', min: 3_000_000, max: 4_999_999 },
  { label: 'Từ 5 triệu', min: 5_000_000 },
];

export function priceLabel(min?: number, max?: number): string {
  const preset = PRICE_RANGES.find((r) => r.min === min && r.max === max);
  if (preset) return preset.label;
  const fmt = (v: number) => new Intl.NumberFormat('vi-VN').format(v);
  if (min !== undefined && max !== undefined) return `${fmt(min)} – ${fmt(max)} ₫`;
  return min !== undefined ? `Từ ${fmt(min)} ₫` : `Đến ${fmt(max ?? 0)} ₫`;
}
