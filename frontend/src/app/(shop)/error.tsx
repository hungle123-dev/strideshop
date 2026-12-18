'use client';

import { ErrorView } from '@/shared/components/error-view';

/** Lỗi trong khu vực cửa hàng: header và footer vẫn còn, chỉ phần nội dung thay bằng trang lỗi. */
export default function ShopError(props: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return <ErrorView {...props} />;
}
