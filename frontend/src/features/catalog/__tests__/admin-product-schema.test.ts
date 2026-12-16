import { describe, expect, it } from 'vitest';
import { categoryOptions } from '../lib/admin-categories';
import { adminProductQuery, parseAdminProductFilter } from '../lib/admin-product-filter';
import {
  colorwayFormSchema,
  emptyColorwayForm,
  emptyProductForm,
  imageProblem,
  moved,
  newColorwayFormSchema,
  productFormSchema,
  sizeOrderOf,
  toColorwayDetails,
  toProductRequest,
} from '../lib/admin-product-schema';
import type { AdminCategory } from '../lib/types';

describe('Lọc sản phẩm ↔ URL (WEB-15)', () => {
  const parse = (query: string) => parseAdminProductFilter(new URLSearchParams(query));

  it('đọc rồi ghi lại ra đúng URL', () => {
    expect(adminProductQuery(parse('q=evo&status=DRAFT&page=3'))).toBe('q=evo&status=DRAFT&page=3');
    expect(adminProductQuery(parse(''))).toBe('');
  });

  it('giá trị lạ coi như không lọc, từ khóa cắt ở 100 ký tự', () => {
    expect(parse('status=HACK&page=-2')).toEqual({ q: '', status: '', page: 1 });
    expect(parse(`q=${'a'.repeat(150)}`).q).toHaveLength(100);
  });
});

describe('Form sản phẩm (WEB-15)', () => {
  const valid = { ...emptyProductForm, name: 'Evo Runner', categoryId: 'c1' };

  it('thuộc tính gửi lên là một object', () => {
    const values = productFormSchema.parse({
      ...valid,
      attributes: [{ key: ' sport ', value: 'running' }],
    });
    expect(toProductRequest(values).attributes).toEqual({ sport: 'running' });
  });

  it('hai thuộc tính cùng tên bị từ chối, không để dòng sau lặng lẽ đè dòng trước', () => {
    const { error } = productFormSchema.safeParse({
      ...valid,
      attributes: [
        { key: 'sport', value: 'running' },
        { key: 'sport', value: 'training' },
      ],
    });
    expect(error?.issues.map(({ path }) => path.join('.'))).toEqual(['attributes.1.key']);
  });

  it('thiếu tên, thiếu danh mục thì báo ở đúng ô', () => {
    const { error } = productFormSchema.safeParse(emptyProductForm);
    expect(error?.issues.map(({ path }) => path[0]).sort()).toEqual(['categoryId', 'name']);
  });
});

describe('Form phối màu (WEB-15)', () => {
  const valid = {
    ...emptyColorwayForm,
    colorName: 'Đen',
    colorFamilies: ['black'],
    listPrice: '1.500.000',
  };
  const wrongFields = (values: object) =>
    colorwayFormSchema.safeParse({ ...valid, ...values }).error?.issues.map(({ path }) => path[0]);

  it('giá gõ có dấu chấm vẫn hiểu; không sale thì không gửi salePrice', () => {
    expect(toColorwayDetails(colorwayFormSchema.parse(valid))).toEqual({
      colorName: 'Đen',
      colorFamilies: ['black'],
      listPrice: { amount: 1_500_000, currency: 'VND' },
      badges: [],
    });
  });

  it('giá sale phải thấp hơn giá niêm yết', () => {
    expect(wrongFields({ salePrice: '1500000' })).toEqual(['salePrice']);
    expect(wrongFields({ salePrice: '1499999' })).toBeUndefined();
  });

  it.each(['', '0', '-5', 'abc', '1000000001'])('giá "%s" bị từ chối', (listPrice) => {
    expect(wrongFields({ listPrice })).toContain('listPrice');
  });

  it('phải có 1 tới 5 nhóm màu', () => {
    expect(wrongFields({ colorFamilies: [] })).toEqual(['colorFamilies']);
    const six = ['black', 'white', 'grey', 'blue', 'red', 'green'];
    expect(wrongFields({ colorFamilies: six })).toEqual(['colorFamilies']);
  });

  it('mã tự thành chữ hoa, sai dạng thì từ chối', () => {
    expect(newColorwayFormSchema.parse({ ...valid, code: ' evo123 ' }).code).toBe('EVO123');
    expect(newColorwayFormSchema.safeParse({ ...valid, code: 'E-1' }).success).toBe(false);
  });
});

describe('Size, ảnh, danh mục (WEB-15)', () => {
  it.each([
    ['42', 420],
    ['42.5', 425],
    ['40 2/3', 407],
    ['41 1/3', 413],
    ['xs', 0],
    ['4XL', 7],
    ['One size', undefined],
    ['', undefined],
  ])('size "%s" xếp ở %s', (label, order) => expect(sizeOrderOf(label)).toBe(order));

  it('chuyển ảnh tới đúng vị trí ở cả hai chiều', () => {
    expect(moved(['a', 'b', 'c'], 0, 2)).toEqual(['b', 'c', 'a']);
    expect(moved(['a', 'b', 'c'], 2, 0)).toEqual(['c', 'a', 'b']);
  });

  it('chặn file sai loại, quá to, quá nhiều trước khi tải lên', () => {
    const png = new File(['x'], 'a.png', { type: 'image/png' });
    const big = new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'b.png', { type: 'image/png' });
    expect(imageProblem([png], 9)).toBeUndefined();
    expect(imageProblem([png], 10)).toMatch(/tối đa 10/);
    expect(imageProblem([big], 0)).toMatch(/5 MB/);
    expect(imageProblem([new File(['x'], 'a.gif', { type: 'image/gif' })], 0)).toMatch(/JPEG/);
  });

  it('danh mục con hiện kèm tên cha', () => {
    const category = (id: string, parentId: string | null, name: string) =>
      ({ id, parentId, name }) as AdminCategory;
    expect(categoryOptions([category('1', null, 'Men'), category('2', '1', 'Shoes')])).toEqual([
      { id: '1', label: 'Men' },
      { id: '2', label: 'Men › Shoes' },
    ]);
  });
});
