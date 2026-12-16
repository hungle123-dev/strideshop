import type { Metadata } from 'next';
import { NewProduct } from '@/features/catalog/admin';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.staff.products.newTitle };

/** Tạo sản phẩm (WEB-15); tạo xong thì sang trang sửa để thêm màu, size, ảnh. */
export default function NewProductPage() {
  return <NewProduct />;
}
