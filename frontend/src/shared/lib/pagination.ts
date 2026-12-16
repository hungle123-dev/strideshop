/** `?page=` là chữ trên URL; không phải số nguyên dương thì coi như trang đầu. */
export function parsePage(raw: string | null): number {
  const page = Number(raw);
  return Number.isSafeInteger(page) && page > 0 ? page : 1;
}

/** Các số trang quanh trang hiện tại, luôn có trang đầu và cuối; `null` là dấu "…". */
export function pageWindow(current: number, total: number, radius = 1): (number | null)[] {
  const pages: (number | null)[] = [];
  for (let p = 1; p <= total; p++) {
    if (p === 1 || p === total || Math.abs(p - current) <= radius) {
      pages.push(p);
    } else if (pages.at(-1) !== null) {
      pages.push(null);
    }
  }
  return pages;
}
