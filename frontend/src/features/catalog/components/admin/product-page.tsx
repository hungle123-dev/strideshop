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
import { PublishChecklist } from './publish-checklist';
import { ProductForm } from './product-form';
import { ProductStatusBadge } from './product-status-badge';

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
      <div className="space-y-8">
        <header className="space-y-4">
          <Link
            href={routes.adminProducts}
            className="inline-block text-sm underline underline-offset-4"
          >
            {p.backToList}
          </Link>
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="page-title">{product.name}</h1>
            <ProductStatusBadge status={product.status} />
            {product.status === 'PUBLISHED' && (
              <div className="flex gap-2 sm:ml-auto">
                {visible && (
                  // tab mới: phần đang gõ dở ở đây còn nguyên
                  <Button asChild variant="outline">
                    <Link href={routes.product(product.slug, visible.code)} target="_blank">
                      {p.viewInShop}
                    </Link>
                  </Button>
                )}
                <ArchiveButton />
              </div>
            )}
          </div>
          {shopOutdated && (
            <p role="status" className="rounded-2xl border bg-card p-4 text-sm">
              {p.shopOutdated}
            </p>
          )}
        </header>
        <OutdatedNotice onReload={onReload} />
        {product.status !== 'PUBLISHED' && <PublishChecklist />}
        <div className="grid items-start gap-8 xl:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
          <div className="min-w-0 xl:order-last">
            <Colorways />
          </div>
          <section className="min-w-0 space-y-5">
            <h2 className="text-lg font-semibold">{p.general}</h2>
            <GeneralInfo categories={categories} />
          </section>
        </div>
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
      className="sticky top-14 z-30 space-y-3 rounded-2xl border border-destructive bg-background p-4"
    >
      {!lastEdit.isLoading && <p className="font-semibold">{who}</p>}
      <p className="text-sm">{p.outdatedNote}</p>
      {failed && <p className="text-sm text-destructive">{p.loadError}</p>}
      <Button onClick={() => void reload()}>{p.reload}</Button>
    </div>
  );
}

function ArchiveButton() {
  const { product } = useProductEditor();
  const edit = useEditProduct();
  return (
    <div className="space-y-2">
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
      submitLabel={p.saveGeneral}
      onSave={(request, keep) =>
        edit.run((version) => adminCatalogApi.editProduct(product.id, version, request), {
          onSuccess: keep,
        })
      }
    >
      <Outcome error={edit.error} saved={edit.saved} warnUnsaved />
    </ProductForm>
  );
}
