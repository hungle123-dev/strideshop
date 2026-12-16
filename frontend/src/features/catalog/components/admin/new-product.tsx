'use client';

import { useMutation } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { adminCatalogApi } from '../../api/admin-catalog.client';
import { useAdminCategories } from '../../hooks/use-admin-products';
import { emptyProductForm } from '../../lib/admin-product-schema';
import { LoadError, Outcome } from './form-fields';
import { ProductForm } from './product-form';

const p = t.staff.products;

/**
 * Tạo sản phẩm. Bấm hai lần hay gửi lại sau khi mất mạng không ra hai sản phẩm: tên ra slug đã có thì
 * server từ chối (409 `PRODUCT_SLUG_TAKEN`).
 */
export function NewProduct() {
  const router = useRouter();
  const categories = useAdminCategories();
  const create = useMutation({
    mutationFn: adminCatalogApi.createProduct,
    onSuccess: ({ id }) => router.push(routes.adminProduct(id)),
  });

  return (
    <div className="space-y-6">
      <h1 className="page-title">{p.newTitle}</h1>
      <p className="text-sm text-muted-foreground">{p.createNote}</p>
      {categories.isPending && <p className="text-muted-foreground">{p.loading}</p>}
      {categories.isError && !categories.data && (
        <LoadError onRetry={() => void categories.refetch()} />
      )}
      {categories.data && (
        <div className="panel">
          <ProductForm
            initial={emptyProductForm}
            categories={categories.data}
            // đã tạo xong thì chờ chuyển trang, không cho bấm thêm
            disabled={create.isPending || create.isSuccess}
            saving={create.isPending}
            submitLabel={p.createSubmit}
            onSave={(request) => create.mutate(request)}
          >
            <Outcome error={create.error} />
          </ProductForm>
        </div>
      )}
    </div>
  );
}
