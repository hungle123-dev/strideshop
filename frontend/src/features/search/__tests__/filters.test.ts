import { describe, expect, it } from 'vitest';
import {
  clearFilters,
  countActive,
  EMPTY_FILTERS,
  type Filters,
  parseFilters,
  serializeFilters,
  toggleFilter,
  updateFilters,
} from '../lib/filters';
import { canonicalHref, pageHref, toApiQuery } from '../lib/listing-urls';

const parse = (query: string) => parseFilters(new URLSearchParams(query));
const serialize = (f: Filters) => serializeFilters(f).toString();
const full: Filters = {
  gender: ['men', 'unisex'],
  line: ['performance'],
  sport: ['running'],
  color: ['black', 'white'],
  size: ['40 2/3', '42', 'XL'],
  priceMin: 1_000_000,
  priceMax: 3_000_000,
  onSale: true,
  sort: 'price_asc',
  page: 3,
};

describe('parseFilters / serializeFilters', () => {
  it('URL trống là bộ lọc rỗng, bộ lọc rỗng là URL trống', () => {
    expect(parse('')).toEqual(EMPTY_FILTERS);
    expect(serialize(EMPTY_FILTERS)).toBe('');
  });

  it.each([
    ['rỗng', EMPTY_FILTERS],
    ['đủ mọi khóa', full],
    ['chỉ giá tối đa', { ...EMPTY_FILTERS, priceMax: 2_000_000 }],
  ])('đi rồi về giữ nguyên: %s', (_, filters) => {
    expect(parse(serialize(filters))).toEqual(filters);
  });

  it('dạng chuẩn: khóa theo thứ tự cố định, giá trị theo danh sách, nối phẩy', () => {
    expect(serialize(full)).toBe(
      'gender=men%2Cunisex&line=performance&sport=running&color=black%2Cwhite' +
        '&size=40+2%2F3%2C42%2CXL&priceMin=1000000&priceMax=3000000&onSale=true&sort=price_asc&page=3',
    );
  });

  it('cùng bộ lọc viết khác nhau ra cùng một URL', () => {
    const a = parse('color=white&color=black&gender=men');
    const b = parse('gender=MEN&color=black,white,black');
    expect(a).toEqual(b);
    expect(serialize(a)).toBe('gender=men&color=black%2Cwhite');
  });

  it('giá trị lạ bị bỏ, không lỗi', () => {
    expect(
      parse(
        'gender=alien&color=black,plaid&size=99&sort=random&page=-2&priceMin=abc&priceMax=1.5&onSale=yes',
      ),
    ).toEqual({ ...EMPTY_FILTERS, color: ['black'] });
    expect(parse('page=2.5').page).toBe(1);
  });

  it('size giữ đúng nhãn kể cả khi URL viết thường', () => {
    expect(parse('size=xl,40%202/3').size).toEqual(['40 2/3', 'XL']);
  });

  it('giá min > max thì đổi chỗ', () => {
    expect(parse('priceMin=3000000&priceMax=1000000')).toMatchObject({
      priceMin: 1_000_000,
      priceMax: 3_000_000,
    });
  });

  it('đọc được searchParams dạng Record của Next', () => {
    expect(parseFilters({ color: ['red', 'black'], sort: 'top_sellers', page: '2' })).toEqual({
      ...EMPTY_FILTERS,
      color: ['black', 'red'],
      sort: 'top_sellers',
      page: 2,
    });
  });
});

describe('đổi bộ lọc', () => {
  const onPage4 = { ...EMPTY_FILTERS, page: 4 };

  it('đổi bộ lọc thì về trang 1, đổi trang thì không', () => {
    expect(toggleFilter(onPage4, 'color', 'red').page).toBe(1);
    expect(updateFilters(onPage4, { sort: 'price_desc' }).page).toBe(1);
    expect(updateFilters(onPage4, { page: 5 }).page).toBe(5);
  });

  it('bật/tắt giá trị, giữ thứ tự chuẩn', () => {
    const red = toggleFilter(EMPTY_FILTERS, 'color', 'red');
    const redBlack = toggleFilter(red, 'color', 'black');
    expect(redBlack.color).toEqual(['black', 'red']);
    expect(toggleFilter(redBlack, 'color', 'red').color).toEqual(['black']);
  });

  it('xóa tất cả giữ cách sắp xếp, đếm bộ lọc đang chọn', () => {
    expect(countActive(full)).toBe(11);
    expect(clearFilters(full)).toEqual({ ...EMPTY_FILTERS, sort: 'price_asc' });
    expect(countActive(clearFilters(full))).toBe(0);
  });
});

describe('toApiQuery', () => {
  it('thêm danh mục, trang và cỡ trang', () => {
    expect(toApiQuery('men-shoes', { ...EMPTY_FILTERS, color: ['black'] }, 24)).toBe(
      'color=black&category=men-shoes&page=1&pageSize=24',
    );
  });
});

describe('listing URLs', () => {
  it('link trang giữ bộ lọc; canonical bỏ bộ lọc, giữ trang', () => {
    const filters = { ...EMPTY_FILTERS, color: ['black'], sort: 'price_asc' as const };
    expect(pageHref('men-shoes', filters, 2)).toBe(
      '/categories/men-shoes?color=black&sort=price_asc&page=2',
    );
    expect(canonicalHref('men-shoes', 2)).toBe('/categories/men-shoes?page=2');
    expect(canonicalHref('men-shoes', 1)).toBe('/categories/men-shoes');
  });
});
