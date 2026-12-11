/** Nhãn hiển thị của badge API; badge lạ hiện nguyên mã. */
export const BADGE_LABEL: Record<string, string> = {
  NEW: 'Mới',
  BEST_SELLER: 'Bán chạy',
  TRENDING: 'Thịnh hành',
};

export const badgeLabel = (badge: string) => BADGE_LABEL[badge] ?? badge;
