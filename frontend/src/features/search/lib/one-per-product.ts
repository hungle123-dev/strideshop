/** API trả mỗi màu một thẻ; giữ màu đầu tiên của mỗi mẫu, không đổi thứ tự. */
export function onePerProduct<T extends { productSlug: string }>(cards: T[]): T[] {
  const seen = new Set<string>();
  return cards.filter(({ productSlug }) => !seen.has(productSlug) && seen.add(productSlug));
}
