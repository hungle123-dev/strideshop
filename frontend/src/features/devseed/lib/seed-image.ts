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

/** Trộn màu hex với `target` (0 hoặc 255 ở mỗi kênh). Màu không phải hex (họ màu lạ) thì giữ nguyên. */
function mix(hex: string, target: number, amount: number): string {
  if (!hex.startsWith('#')) return hex;
  const n = parseInt(hex.slice(1), 16);
  return `#${[16, 8, 0]
    .map((shift) => (n >> shift) & 255)
    .map((c) => Math.round(c + (target - c) * amount))
    .map((c) => c.toString(16).padStart(2, '0'))
    .join('')}`;
}

const tint = (hex: string, amount: number) => mix(hex, 255, amount);
const shade = (hex: string, amount: number) => mix(hex, 0, amount);

/**
 * Một dáng giày: đường viền thân, đế và các mảng chồng lên. Toạ độ trong khung 400×400, mũi giày quay
 * sang phải, mặt đất ở y = 290. Các họa tiết là hình khối chung chung, không giống logo nào.
 */
interface Silhouette {
  upper: string;
  /** Lớp lót cổ giày, vẽ phía sau thân. */
  collar: string;
  midsole: string;
  outsole: string;
  toe: string;
  heel: string;
  /** Mảng trang trí bên hông. */
  accent: string;
  /** Dây giày: từng đoạn ngang trên lưỡi gà. */
  laces: string;
  eyestay: string;
}

const RUNNER: Silhouette = {
  collar:
    'M76 150C92 138 108 150 120 160C138 170 152 158 166 132C174 120 192 120 198 132L214 168L120 196L80 182Z',
  upper:
    'M70 254C58 226 60 186 72 154C76 144 86 146 92 156C104 176 132 184 152 168C164 158 170 146 178 138C196 164 226 184 262 196C304 208 342 220 350 254Z',
  midsole:
    'M54 244C96 254 140 244 186 250C240 258 300 258 354 240C368 244 366 266 350 274C326 284 290 286 250 286L96 286C66 286 48 276 46 262C46 252 48 246 54 244Z',
  outsole:
    'M52 274C64 284 80 286 98 286L250 286C290 286 326 284 352 272C346 288 318 294 280 294L92 294C70 294 56 288 52 274Z',
  toe: 'M284 202C322 212 344 226 350 254L276 256C286 238 290 220 284 202Z',
  heel: 'M70 254C58 226 60 186 72 154C76 144 86 146 92 156C96 186 106 222 128 252Z',
  accent: 'M134 250C160 230 184 206 196 176L250 203C242 224 228 242 212 252Z',
  eyestay:
    'M170 148C174 142 176 140 178 138C196 164 226 184 262 196L250 210C214 200 184 178 170 148Z',
  laces: 'M184 162l20-14M200 176l20-14M217 187l19-14M235 196l17-13',
};

const COURT: Silhouette = {
  collar:
    'M74 152C94 142 112 152 126 160C144 166 158 150 170 130C180 120 196 122 202 134L214 170L120 196L78 184Z',
  upper:
    'M68 256C62 224 62 186 70 156C74 148 84 148 92 158C108 174 136 180 154 164C166 154 174 144 182 136C200 162 222 180 254 190C302 198 344 210 348 256Z',
  midsole:
    'M58 246L350 246C358 246 360 252 360 260L360 274C360 282 354 286 346 286L66 286C56 286 52 280 52 272L52 256C52 250 54 246 58 246Z',
  outsole: 'M52 276L360 276L360 284C360 290 356 294 348 294L64 294C56 294 52 290 52 284Z',
  toe: 'M276 194C322 202 346 214 348 247L262 247C262 224 266 206 276 194Z',
  heel: 'M66 247C62 220 62 186 70 156C74 148 84 148 92 158C92 190 96 220 106 247Z',
  accent: 'M128 247L166 186L208 202L186 247Z',
  eyestay:
    'M172 148C176 142 180 138 182 136C200 162 222 180 254 190L246 206C210 198 184 178 172 148Z',
  laces: 'M188 160l19-14M203 173l19-14M219 183l19-14M236 190l17-13',
};

const HIGH_TOP: Silhouette = {
  collar:
    'M80 98C100 88 118 100 134 104C150 106 160 96 170 84C182 76 196 80 200 92L212 150L120 180L84 160Z',
  upper:
    'M70 254C62 210 68 150 76 104C80 94 90 94 98 104C112 120 140 124 160 112C168 106 174 98 180 92C188 132 208 166 248 186C300 198 344 212 350 254Z',
  midsole:
    'M54 242C100 250 150 244 200 248C260 252 310 250 354 238C366 244 366 266 350 276L70 286C52 284 46 270 46 258C46 250 48 244 54 242Z',
  outsole:
    'M48 268C56 280 70 284 96 284L290 282C320 280 344 276 358 264C358 284 336 294 296 294L90 294C64 294 50 286 48 268Z',
  toe: 'M274 193C320 203 344 218 350 250L262 252C270 232 276 212 274 193Z',
  heel: 'M70 250C62 210 66 160 74 116C96 150 92 210 118 250Z',
  accent:
    'M98 168C130 168 164 160 188 140L198 160C170 184 132 192 98 190ZM130 250C164 238 192 216 208 184L230 196C214 224 190 242 164 251Z',
  eyestay:
    'M166 106C172 102 176 96 180 92C188 132 208 166 248 186L236 202C196 182 172 148 166 106Z',
  laces: 'M172 120l20-8M177 138l20-10M187 156l20-12M201 172l19-13M219 186l17-13',
};

const TRAIL: Silhouette = {
  collar: RUNNER.collar,
  upper:
    'M68 254C56 224 58 184 70 152C74 142 86 144 92 156C106 176 132 184 152 168C164 158 170 146 178 138C194 162 224 180 260 192C308 204 346 218 352 254Z',
  midsole:
    'M52 240C92 252 132 238 176 246C236 258 300 256 356 236C370 246 366 264 352 272L330 280L80 282C56 280 44 268 44 256C44 248 46 242 52 240Z',
  outsole:
    'M46 264L60 278L64 294L86 294L92 282L112 282L116 294L140 294L146 282L168 282L172 294L196 294L202 282L224 282L228 294L252 294L258 282L280 282L284 294L308 292L314 280L334 286L352 278L362 256C340 270 300 272 250 272L90 270C70 270 54 268 46 264Z',
  toe: 'M270 196C318 206 348 222 352 250L256 254C244 240 290 226 270 196Z',
  heel: RUNNER.heel,
  accent:
    'M122 248L152 198L178 216L206 180L234 194L264 238L238 248L212 214L184 246L154 226L142 250Z',
  eyestay: RUNNER.eyestay,
  laces: RUNNER.laces,
};

const SILHOUETTES = [RUNNER, COURT, HIGH_TOP, TRAIL];

function shoe(s: Silhouette, p: Palette): string {
  return `
  <ellipse cx="205" cy="297" rx="160" ry="11" fill="url(#shadow)"/>
  <path d="${s.collar}" fill="${p.lining}"/>
  <path d="${s.upper}" fill="url(#body)"/>
  <path d="${s.upper}" fill="url(#mesh)"/>
  <path d="${s.toe}" fill="${p.panel}"/>
  <path d="${s.heel}" fill="${p.panel}"/>
  <path d="${s.accent}" fill="${p.accent}"/>
  <path d="${s.eyestay}" fill="${p.accent}"/>
  <path d="${s.laces}" stroke="${p.laces}" stroke-width="6.5" stroke-linecap="round" fill="none"/>
  <path d="${s.upper}" fill="url(#shine)"/>
  <path d="${s.midsole}" fill="url(#foam)"/>
  <path d="${s.outsole}" fill="${p.sole}"/>`;
}

const TEE =
  'M150 78C166 96 234 96 250 78L292 92C306 98 314 110 318 124L338 184L290 202L278 170L282 326C256 334 144 334 118 326L122 170L110 202L62 184L82 124C86 110 94 98 108 92Z';
const LEFT_SLEEVE = 'M108 92C94 98 86 110 82 124L62 184L110 202L122 170C122 140 118 112 108 92Z';
const RIGHT_SLEEVE =
  'M292 92C306 98 314 110 318 124L338 184L290 202L278 170C278 140 282 112 292 92Z';

function apparel(p: Palette): string {
  return `
  <ellipse cx="200" cy="346" rx="106" ry="8" fill="url(#shadow)"/>
  <path d="M150 78C166 66 234 66 250 78C234 104 166 104 150 78Z" fill="${p.lining}"/>
  <path d="${TEE}" fill="url(#body)"/>
  <path d="${LEFT_SLEEVE}${RIGHT_SLEEVE}" fill="${p.panel}"/>
  <path d="M121 214L280 150L281 186L120 250Z" fill="${p.accent}"/>
  <path d="M119 262L281 198L281 208L119 272Z" fill="${p.accent}" opacity=".6"/>
  <path d="M150 78C166 96 234 96 250 78L257 81C238 108 162 108 143 81Z" fill="${p.accent}"/>
  <path d="${TEE}" fill="url(#mesh)"/>
  <path d="M140 196C148 240 144 290 136 326M262 190C252 240 258 290 264 324" stroke="#000" stroke-opacity=".08" stroke-width="7" fill="none" stroke-linecap="round"/>
  <path d="${TEE}" fill="url(#shine)"/>`;
}

interface Palette {
  main: string;
  light: string;
  dark: string;
  panel: string;
  accent: string;
  lining: string;
  laces: string;
  sole: string;
}

function paletteOf(colors: string[]): Palette {
  const main = familyHex(colors[0] ?? 'grey');
  const pale = colors[0] === 'white' || colors[0] === 'beige';
  const second = colors[1] && familyHex(colors[1]);
  return {
    main,
    light: tint(main, pale ? 0.5 : 0.22),
    dark: shade(main, pale ? 0.1 : 0.28),
    panel: shade(main, pale ? 0.07 : 0.16),
    accent: second ?? (pale ? shade(main, 0.2) : tint(main, colors[0] === 'black' ? 0.3 : 0.6)),
    lining: shade(second ?? main, 0.4),
    laces: pale ? '#ffffff' : '#f5f5f5',
    sole: second ? shade(second, 0.12) : shade(main, pale ? 0.3 : 0.4),
  };
}

/** Cùng một mẫu (mã chỉ khác số cuối là số thứ tự màu) thì cùng một dáng giày. */
function silhouetteOf(code: string): Silhouette {
  let hash = 7;
  for (const ch of code.slice(0, -1)) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return SILHOUETTES[hash % SILHOUETTES.length];
}

/** Mỗi ảnh của một colorway một góc: nghiêng, lật, cận cảnh, đặt thẳng. */
const VIEWS = [
  'translate(0 -8) rotate(-9 200 220)',
  'translate(400 -8) scale(-1 1)',
  'translate(-250 -230) scale(1.75)',
  'translate(0 -8)',
];
const APPAREL_VIEWS = [
  '',
  'rotate(-7 200 200)',
  'translate(-150 -90) scale(1.75)',
  'translate(40 44) scale(.8)',
];

export function renderSeedImage({ kind, colors, code, n }: SeedImageParams): string {
  const p = paletteOf(colors);
  const isShoe = kind === 'shoe';
  const views = isShoe ? VIEWS : APPAREL_VIEWS;

  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400" width="800" height="800" role="img" aria-label="${kind} ${colors.join('/')} ${code} #${n}">
  <defs>
    <radialGradient id="studio" cx=".5" cy=".42" r=".75"><stop offset="0" stop-color="#f9f9f9"/><stop offset="1" stop-color="#efefef"/></radialGradient>
    <radialGradient id="shadow"><stop offset="0" stop-color="#171717" stop-opacity=".38"/><stop offset="1" stop-color="#171717" stop-opacity="0"/></radialGradient>
    <linearGradient id="body" x1="0" y1="0" x2=".25" y2="1"><stop offset="0" stop-color="${p.light}"/><stop offset=".5" stop-color="${p.main}"/><stop offset="1" stop-color="${p.dark}"/></linearGradient>
    <linearGradient id="foam" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="1" stop-color="#d9d9d9"/></linearGradient>
    <linearGradient id="shine" x1=".1" y1="0" x2=".5" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".26"/><stop offset=".45" stop-color="#fff" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".16"/></linearGradient>
    <pattern id="mesh" width="6" height="6" patternUnits="userSpaceOnUse" patternTransform="rotate(35)"><circle cx="2" cy="2" r=".9" fill="#000" fill-opacity=".1"/></pattern>
  </defs>
  <rect width="400" height="400" fill="url(#studio)"/>
  <g transform="${views[(n - 1) % views.length]}">${isShoe ? shoe(silhouetteOf(code), p) : apparel(p)}</g>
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
