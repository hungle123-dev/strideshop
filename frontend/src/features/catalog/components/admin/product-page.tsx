'use client';

import { useIsMutating } from '@tanstack/react-query';
import Link from 'next/link';
import { useState } from 'react';
import { useSession } from '@/features/identity';
import { t } from '@/shared/i18n';
import { ApiError } from '@/shared/lib/api-client';
import { formatDateTime } from '@/shared/lib/date';
import { routes } from '@/shared/lib/routes';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/shared/ui/alert-dialog';
import { Button } from '@/shared/ui/button';
import { adminCatalogApi, adminCatalogKeys } from '../../api/admin-catalog.client';
import { useAdminCategories, useAdminProduct, useLastEdit } from '../../hooks/use-admin-products';
import {
  ProductEditorProvider,
  useEditProduct,
  useProductEditor,
  useProductSnapshot,
} from '../../hooks/use-product-editor';
import { productFormOf } from '../../lib/admin-product-schema';
import type { AdminCategory, AdminProduct } from '../../lib/types';
import { Colorways } from './colorways';
import { LoadError, Outcome } from './form-fields';
import { ProductForm } from './product-form';

const p = t.staff.products;

/** Trang sửa một sản phẩm (WEB-15). Mỗi phần tự lưu; `useProductEditor` giữ cho không phần nào đè lên người khác. */
export function AdminProductPage({ productId }: { productId: string }) {
  const product = useAdminProduct(productId);
  const categories = useAdminCategories();
  const [loads, setLoads] = useState(0);

  // Bắt đầu sửa từ bản vừa tải, không từ bản còn trong bộ nhớ của lần mở trước.
  if (!product.isFetchedAfterMount || categories.isPending) {
    return <p className="text-muted-foreground">{p.loading}</p>;
  }
  if (product.error instanceof ApiError && [400, 404].includes(product.error.status)) {
    return (
      <div className="space-y-4 py-12 text-center">
        <p>{p.notFound}</p>
        <Button asChild>
          <Link href={routes.adminProducts}>{p.backToList}</Link>
        </Button>
      </div>
    );
  }
  if (!product.data || !categories.data) {
    const retry = () => void Promise.all([product.refetch(), categories.refetch()]);
    return <LoadError onRetry={retry} />;
  }

  const reload = async () => {
    const { isSuccess } = await product.refetch();
    if (isSuccess) setLoads((n) => n + 1);
    return isSuccess;
  };
  // key: tải lại thì dựng lại cả trang, mọi ô và `version` cùng lấy từ bản mới
  return (
    <Editor key={loads} latest={product.data} categories={categories.data} onReload={reload} />
  );
}

function Editor({
  latest,
  categories,
  onReload,
}: {
  latest: AdminProduct;
  categories: AdminCategory[];
  onReload: () => Promise<boolean>;
}) {
  const editor = useProductSnapshot(latest);
  const { product, shopOutdated } = editor;
  const visible = product.colorways.find(({ hidden }) => !hidden);

  return (
    <ProductEditorProvider value={editor}>
      <div className="space-y-10">
        <header className="space-y-4">
          <Link href={routes.adminProducts} className="text-sm underline underline-offset-4">
            {p.backToList}
          </Link>
          <h1 className="font-heading text-3xl font-bold uppercase">{product.name}</h1>
          <div className="flex flex-wrap items-center gap-3">
            <span className="rounded-md bg-muted px-2 py-1 text-sm font-medium">
              {p.statuses[product.status]}
            </span>
            {product.status === 'PUBLISHED' && visible && (
              // tab mới: phần đang gõ dở ở đây còn nguyên
              <Button asChild variant="outline">
                <Link href={routes.product(product.slug, visible.code)} target="_blank">
                  {p.viewInShop}
                </Link>
              </Button>
            )}
          </div>
          <StatusActions />
          {shopOutdated && (
            <p role="status" className="rounded-lg border p-4 text-sm">
              {p.shopOutdated}
            </p>
          )}
        </header>
        <OutdatedNotice onReload={onReload} />
        <section className="space-y-4">
          <h2 className="font-heading text-xl font-semibold uppercase">{p.general}</h2>
          <GeneralInfo categories={categories} />
        </section>
        <Colorways />
      </div>
    </ProductEditorProvider>
  );
}

/**
 * Nói rõ ai vừa sửa. Không tự tải lại: admin có thể đang gõ dở. Chừng nào chưa tải lại thì `version` gửi
 * đi vẫn là bản cũ, nên không có cách nào đè lên thay đổi của người kia.
 */
function OutdatedNotice({ onReload }: { onReload: () => Promise<boolean> }) {
  const { product, outdated } = useProductEditor();
  // đang lưu: bản mới thấy được có thể chính là lần lưu này, chờ câu trả lời đã
  const saving = useIsMutating({ mutationKey: adminCatalogKeys.edits(product.id) }) > 0;
  const shown = outdated && !saving;
  const session = useSession();
  const lastEdit = useLastEdit(product.id, product.version, shown);
  const [failed, setFailed] = useState(false);
  if (!shown) return null;

  const me = session.status === 'signed-in' ? session.account.email : undefined;
  const { email, at } = lastEdit.data ?? {};
  const who =
    !email || !at
      ? p.editedBySomeone
      : email === me
        ? p.editedByYou(formatDateTime(at))
        : p.editedBy(email, formatDateTime(at));
  const reload = async () => {
    setFailed(false);
    if (!(await onReload())) setFailed(true);
  };

  return (
    <div
      role="alert"
      className="sticky top-16 z-30 space-y-3 rounded-lg border border-destructive bg-background p-4"
    >
      {!lastEdit.isLoading && <p className="font-semibold">{who}</p>}
      <p className="text-sm">{p.outdatedNote}</p>
      {failed && <p className="text-sm text-destructive">{p.loadError}</p>}
      <Button onClick={() => void reload()}>{p.reload}</Button>
    </div>
  );
}

function StatusActions() {
  const { product } = useProductEditor();
  const edit = useEditProduct();
  return (
    <div className="space-y-2">
      {product.status === 'PUBLISHED' ? (
        <AlertDialog>
          <AlertDialogTrigger asChild>
            <Button variant="outline" disabled={edit.busy}>
              {p.archive}
            </Button>
          </AlertDialogTrigger>
          <AlertDialogContent>
            <AlertDialogTitle>{p.archiveTitle}</AlertDialogTitle>
            <AlertDialogDescription>{p.archiveNote}</AlertDialogDescription>
            <AlertDialogFooter>
              <AlertDialogCancel>{p.keep}</AlertDialogCancel>
              <AlertDialogAction
                onClick={() => edit.run((version) => adminCatalogApi.archive(product.id, version))}
              >
                {p.archive}
              </AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      ) : (
        <Button
          disabled={edit.busy}
          onClick={() => edit.run((version) => adminCatalogApi.publish(product.id, version))}
        >
          {p.publish}
        </Button>
      )}
      <Outcome error={edit.error} />
    </div>
  );
}

function GeneralInfo({ categories }: { categories: AdminCategory[] }) {
  const { product } = useProductEditor();
  const edit = useEditProduct();
  return (
    <ProductForm
      initial={productFormOf(product)}
      categories={categories}
      disabled={edit.busy}
      saving={edit.saving}
      onSave={(request, keep) =>
        edit.run((version) => adminCatalogApi.editProduct(product.id, version, request), {
          onSuccess: keep,
        })
      }
    >
      <Outcome error={edit.error} saved={edit.saved} />
    </ProductForm>
  );
}
