'use client';

import { ErrorView } from '@/shared/components/error-view';
import './globals.css';

/**
 * Lỗi ngay ở layout gốc (REV-07, U-5): trang này thay cả `<html>` nên tự dựng khung. Lỗi trong
 * cửa hàng hay trang admin thì `error.tsx` của khu vực đó bắt trước, header vẫn còn.
 */
export default function GlobalError(props: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return (
    <html lang="vi">
      <body className="flex min-h-full flex-col">
        <ErrorView {...props} />
      </body>
    </html>
  );
}
