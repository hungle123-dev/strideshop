import { z } from 'zod';
import { t } from '@/shared/i18n';
import type { Money } from '@/shared/lib/api-types';
import type { AdminColorway, AdminProduct, EditColorwayRequest, ProductRequest } from './types';

/**
 * Luật form của màn hình catalog (WEB-15), chép theo các `…Request` của backend. Backend vẫn kiểm lại;
 * ở đây chỉ để báo lỗi ngay cạnh ô.
 */
const p = t.staff.products;
const v = t.validation;

const text = (label: string, max: number) =>
  z.string().trim().min(1, v.required(label.toLowerCase())).max(max, v.tooLong(max));

// ---------------------------------------------------------------- thông tin chung

export const LINES = ['PERFORMANCE', 'SPORTSWEAR', 'HERITAGE', 'OTHER'] as const;
export const GENDERS = ['MEN', 'WOMEN', 'KIDS', 'UNISEX'] as const;
export const MAX_ATTRIBUTES = 30;

export const productFormSchema = z.object({
  name: text(p.name, 150),
  description: z.string().trim().max(5000, v.tooLong(5000)),
  line: z.enum(LINES),
  gender: z.enum(GENDERS),
  categoryId: z.string().min(1, p.categoryRequired),
  attributes: z
    .array(z.object({ key: text(p.attributeName, 50), value: text(p.attributeValue, 200) }))
    .max(MAX_ATTRIBUTES)
    .superRefine((rows, ctx) => {
      // gửi lên là một object: hai dòng cùng tên thì dòng sau lặng lẽ đè dòng trước
      rows.forEach((row, i) => {
        if (rows.findIndex((other) => other.key === row.key) < i) {
          ctx.addIssue({ code: 'custom', message: p.attributeTwice, path: [i, 'key'] });
        }
      });
    }),
  promotionExcluded: z.boolean(),
});

export type ProductFormValues = z.input<typeof productFormSchema>;

export const emptyProductForm: ProductFormValues = {
  name: '',
  description: '',
  line: 'PERFORMANCE',
  gender: 'MEN',
  categoryId: '',
  attributes: [],
  promotionExcluded: false,
};

export function productFormOf(product: AdminProduct): ProductFormValues {
  return {
    name: product.name,
    description: product.description ?? '',
    line: product.line,
    gender: product.gender,
    categoryId: product.categoryId,
    attributes: Object.entries(product.attributes).map(([key, value]) => ({ key, value })),
    promotionExcluded: product.promotionExcluded,
  };
}

export function toProductRequest(values: z.output<typeof productFormSchema>): ProductRequest {
  return {
    ...values,
    attributes: Object.fromEntries(values.attributes.map(({ key, value }) => [key, value])),
  };
}

// ---------------------------------------------------------------- phối màu

const CURRENCY = 'VND';
const MAX_PRICE = 1_000_000_000;
export const MAX_COLOR_FAMILIES = 5;
/** Nhóm màu khách lọc được ở PLP. */
export const COLOR_FAMILIES = Object.keys(t.listing.facetValues.color);
/** Không có NEW: backend tự tính từ ngày phát hành. */
export const BADGES = ['BEST_SELLER', 'AWARD_WINNING', 'BEST_SELLING_GIFT', 'TRENDING'] as const;

/** Gõ `1.500.000` hay `1500000` đều được; rỗng giữ nguyên là rỗng. */
const digits = z.string().transform((raw) => raw.replace(/[\s.,₫]/g, ''));
const price = digits.pipe(
  z
    .string()
    .regex(/^\d+$/, p.priceInvalid)
    .refine((raw) => Number(raw) > 0 && Number(raw) <= MAX_PRICE, p.priceInvalid),
);

const colorwayFields = {
  colorName: text(p.colorName, 100),
  colorFamilies: z
    .array(z.string())
    .min(1, p.familiesRequired)
    .max(MAX_COLOR_FAMILIES, p.familiesTooMany(MAX_COLOR_FAMILIES)),
  listPrice: price,
  salePrice: digits.pipe(z.union([z.literal(''), price], { error: p.priceInvalid })),
  badges: z.array(z.enum(BADGES)),
};

const saleBelowList = (values: { listPrice: string; salePrice: string }) =>
  values.salePrice === '' || Number(values.salePrice) < Number(values.listPrice);
const SALE_ISSUE = { message: p.saleNotLower, path: ['salePrice'] };

export const colorwayFormSchema = z
  .object({ code: z.string(), ...colorwayFields })
  .refine(saleBelowList, SALE_ISSUE);

/** Thêm mới thì có thêm mã, không đổi được về sau. */
export const newColorwayFormSchema = z
  .object({
    code: z
      .string()
      .trim()
      .toUpperCase()
      .regex(/^[A-Z0-9]{4,12}$/, p.codeInvalid),
    ...colorwayFields,
  })
  .refine(saleBelowList, SALE_ISSUE);

export type ColorwayFormValues = z.input<typeof colorwayFormSchema>;

export const emptyColorwayForm: ColorwayFormValues = {
  code: '',
  colorName: '',
  colorFamilies: [],
  listPrice: '',
  salePrice: '',
  badges: [],
};

const typed = (money: Money | null | undefined) => (money ? String(money.amount) : '');
const isManual = (badge: string): badge is (typeof BADGES)[number] =>
  (BADGES as readonly string[]).includes(badge);

export function colorwayFormOf(colorway: AdminColorway): ColorwayFormValues {
  return {
    code: colorway.code,
    colorName: colorway.colorName,
    colorFamilies: colorway.colorFamilies,
    listPrice: typed(colorway.listPrice),
    salePrice: typed(colorway.salePrice),
    badges: colorway.badges.filter(isManual),
  };
}

type ColorwayDetails = Omit<EditColorwayRequest, 'version' | 'hidden'>;

export function toColorwayDetails(values: z.output<typeof colorwayFormSchema>): ColorwayDetails {
  const money = (amount: string) => ({ amount: Number(amount), currency: CURRENCY });
  return {
    colorName: values.colorName,
    colorFamilies: values.colorFamilies,
    listPrice: money(values.listPrice),
    ...(values.salePrice && { salePrice: money(values.salePrice) }),
    badges: values.badges,
  };
}

// ---------------------------------------------------------------- size

const LETTER_SIZES = ['XS', 'S', 'M', 'L', 'XL', '2XL', '3XL', '4XL'];

/**
 * Số để xếp size, tính từ nhãn như dữ liệu mẫu: `42` → 420, `40 2/3` → 407, `XS` → 0. Nhãn lạ thì
 * `undefined`: admin tự nhập.
 */
export function sizeOrderOf(label: string): number | undefined {
  const size = label.trim().toUpperCase();
  const letter = LETTER_SIZES.indexOf(size);
  if (letter >= 0) return letter;
  const match = /^(\d{1,3})(?:[.,](\d)| ([12])\/3)?$/.exec(size);
  if (!match) return undefined;
  const [, whole, tenth, thirds] = match;
  return Number(whole) * 10 + (tenth ? Number(tenth) : thirds ? { 1: 3, 2: 7 }[thirds as '1'] : 0);
}

// ---------------------------------------------------------------- ảnh

/** Như `ImageFormat`, `Colorway.MAX_IMAGES` ở backend. */
export const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
export const MAX_IMAGES = 10;

/** Câu báo khi chọn file không nhận được, `undefined` khi nhận được hết. */
export function imageProblem(files: File[], already: number): string | undefined {
  if (files.some((file) => !IMAGE_TYPES.includes(file.type))) return p.imageType;
  if (files.some((file) => file.size === 0 || file.size > MAX_IMAGE_BYTES)) return p.imageTooBig;
  if (already + files.length > MAX_IMAGES) return p.tooManyImages(MAX_IMAGES);
  return undefined;
}

/** Chuyển phần tử ở `from` tới vị trí `to`, các phần tử còn lại giữ thứ tự. */
export function moved<T>(items: T[], from: number, to: number): T[] {
  const rest = items.filter((_, i) => i !== from);
  return [...rest.slice(0, to), items[from], ...rest.slice(to)];
}
