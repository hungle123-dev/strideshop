import { AdminGate } from '@/features/identity';

/** Quản lý sản phẩm (WEB-15): chỉ `ADMIN`, nhân viên thì không. */
export default function AdminProductsLayout({ children }: LayoutProps<'/admin/products'>) {
  return <AdminGate>{children}</AdminGate>;
}
