/**
 * Ảnh SVG giữ chỗ cho dữ liệu seed (WEB-08, D-4): hình giày hoặc áo chung chung, không thương hiệu,
 * tô theo họ màu của colorway. URL do backend seed sinh: `/seed-img/{kind}/{colors}/{code}/{n}.svg`.
 */

export type SeedImageKind = 'shoe' | 'apparel';

export interface SeedImageParams {
  kind: SeedImageKind;
  colors: string[];
  code: string;
  n: number;
}

const FAMILY_HEX: Record<string, string> = {
  black: '#1c1c1c',
  white: '#f2f2f2',
  grey: '#8b9099',
  blue: '#1f3f8f',
  red: '#d12b2b',
  green: '#5f9e12',
  yellow: '#f2c418',
  pink: '#f07ab4',
  beige: '#d8c4a2',
};

/** Họ màu lạ: lấy màu từ hash của tên để vẫn ổn định. */
function familyHex(family: string): string {
  const known = FAMILY_HEX[family];
  if (known) return known;
  let hash = 0;
  for (const ch of family) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return `hsl(${hash % 360} 55% 45%)`;
}

/** Trộn màu hex với trắng, `amount` 0..1 (1 = trắng). Màu không phải hex thì dùng xám nhạt. */
function tint(hex: string, amount: number): string {
  if (!hex.startsWith('#')) return '#ececec';
  const n = parseInt(hex.slice(1), 16);
  const mix = (c: number) => Math.round(c + (255 - c) * amount);
  const r = mix((n >> 16) & 255);
  const g = mix((n >> 8) & 255);
  const b = mix(n & 255);
  return `#${((r << 16) | (g << 8) | b).toString(16).padStart(6, '0')}`;
}

const SHOE = `
  <path d="M58 262h288a10 10 0 0 1 0 20H66a12 12 0 0 1-8-20z" fill="ACCENT"/>
  <path d="M64 262c-4-34 18-52 58-58l62-46c16-12 38-8 48 8l14 22c44 4 86 20 100 52 4 10 4 18 0 22z" fill="MAIN" stroke="OUTLINE" stroke-width="3"/>
  <path d="M150 214l22-14M170 200l22-14M190 186l22-14" stroke="ACCENT" stroke-width="7" stroke-linecap="round"/>
  <path d="M232 214c30 4 58 14 72 30" fill="none" stroke="ACCENT" stroke-width="10" stroke-linecap="round"/>`;

const APPAREL = `
  <path d="M146 92l38-12c8 18 24 26 32 26s24-8 32-26l38 12 58 52-32 36-24-18v170H152V162l-24 18-32-36z" fill="MAIN" stroke="OUTLINE" stroke-width="3"/>
  <path d="M152 214h132" stroke="ACCENT" stroke-width="12"/>`;

/** Mỗi ảnh của một colorway nhìn khác nhau một chút: lật, phóng, nghiêng. */
const VIEWS = [
  '',
  'translate(400 0) scale(-1 1)',
  'translate(-80 -70) scale(1.35)',
  'rotate(-10 200 200)',
];

export function renderSeedImage({ kind, colors, code, n }: SeedImageParams): string {
  const main = familyHex(colors[0] ?? 'grey');
  const accent = colors[1]
    ? familyHex(colors[1])
    : tint(main, main === FAMILY_HEX.white ? 0 : 0.55);
  const background = tint(main, main === FAMILY_HEX.white ? 0 : 0.85);
  const outline = main === FAMILY_HEX.white ? '#b5b5b5' : 'none';
  const shape = (kind === 'shoe' ? SHOE : APPAREL)
    .replaceAll('MAIN', main)
    .replaceAll('ACCENT', main === FAMILY_HEX.white && !colors[1] ? '#c9c9c9' : accent)
    .replaceAll('OUTLINE', outline);
  const view = VIEWS[(n - 1) % VIEWS.length];

  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400" width="800" height="800" role="img" aria-label="${kind} ${colors.join('/')} ${code} #${n}">
  <rect width="400" height="400" fill="${main === FAMILY_HEX.white ? '#e9e9e9' : background}"/>
  <g transform="${view}">${shape}</g>
  <text x="380" y="384" text-anchor="end" font-family="sans-serif" font-size="14" fill="#00000066">${code} · ${n}</text>
</svg>`;
}

const KIND = /^(shoe|apparel)$/;
const COLORS = /^[a-z]+(-[a-z]+)*$/;
const CODE = /^[A-Z0-9]{1,20}$/;
const FILE = /^([1-9]\d?)\.svg$/;

/** Kiểm tra tham số URL; sai định dạng trả `null` (route trả 404). Chỉ ký tự an toàn lọt vào SVG. */
export function parseSeedImageParams(raw: {
  kind: string;
  colors: string;
  code: string;
  n: string;
}): SeedImageParams | null {
  const file = FILE.exec(raw.n);
  if (!KIND.test(raw.kind) || !COLORS.test(raw.colors) || !CODE.test(raw.code) || !file) {
    return null;
  }
  return {
    kind: raw.kind as SeedImageKind,
    colors: raw.colors.split('-'),
    code: raw.code,
    n: Number(file[1]),
  };
}
