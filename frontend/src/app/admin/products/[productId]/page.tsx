import type { Metadata } from 'next';
import { Suspense } from 'react';
import { AdminProductPage } from '@/features/catalog/admin';
import { t } from '@/shared/i18n';

export const metadata: Metadata = { title: t.staff.products.detailTitle };

type Props = PageProps<'/admin/products/[productId]'>;

/** Sửa một sản phẩm: thông tin, màu, size, ảnh, kho, đưa ra bán (WEB-15). */
export default function EditProductPage(props: Props) {
  return (
    <Suspense fallback={null}>
      <Product {...props} />
    </Suspense>
  );
}

async function Product({ params }: Props) {
  const { productId } = await params;
  // key: sang sản phẩm khác thì chữ đang gõ và `version` của sản phẩm trước không theo sang
  return <AdminProductPage key={productId} productId={productId} />;
}
