/**
 * Câu chữ giao diện (ADR-0009). Hiện shop chỉ có tiếng Việt nên dùng một từ điển có kiểu, không
 * cần thư viện: `t.cart.empty`, `t.cart.lineCount(3)`. Khi cần thêm ngôn ngữ, thay bằng next-intl
 * và giữ nguyên cấu trúc khóa.
 */
import { vi } from './vi';

export const t = vi;
export type Messages = typeof vi;

/** Nhãn badge/dòng sản phẩm từ mã API; mã lạ hiện nguyên mã, dòng `OTHER` không hiện. */
export const badgeLabel = (badge: string) => t.product.badges[badge] ?? badge;
export const lineLabel = (line: string): string | undefined => t.product.lines[line];
