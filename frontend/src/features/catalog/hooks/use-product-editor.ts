'use client';

import { useIsMutating, useMutation, useQueryClient } from '@tanstack/react-query';
import { createContext, useContext, useState } from 'react';
import { adminCatalogKeys, refreshShop } from '../api/admin-catalog.client';
import { isConflict, isUncertain } from '../lib/admin-errors';
import type { AdminProduct } from '../lib/types';

/**
 * Sửa một sản phẩm mà không đè lên người khác (WEB-15).
 *
 * `product` là **bản admin đang nhìn**: mọi ô trong trang được điền từ nó, và `version` gửi đi là của nó.
 * Nó chỉ đổi khi chính admin này lưu xong. Trang vẫn tải lại ngầm (`latest`), nhưng chỉ để biết có bản
 * mới hơn hay không. Nếu lấy luôn `version` từ bản tải ngầm thì ô vẫn là chữ cũ mà `version` đã mới:
 * server không từ chối nữa và thay đổi của người kia mất mà không ai hay.
 */
export interface ProductEditor {
  product: AdminProduct;
  /** Đã có bản mới hơn bản đang nhìn: phải tải lại mới sửa tiếp được. */
  outdated: boolean;
  /** Vừa lưu xong nhưng chưa báo được cho cửa hàng bỏ bản cache cũ. */
  shopOutdated: boolean;
  saved: (product: AdminProduct) => void;
  refused: () => void;
}

const EditorContext = createContext<ProductEditor | null>(null);
export const ProductEditorProvider = EditorContext.Provider;

export function useProductEditor(): ProductEditor {
  const editor = useContext(EditorContext);
  if (!editor) throw new Error('useProductEditor must be used inside ProductEditorProvider');
  return editor;
}

export function useProductSnapshot(latest: AdminProduct): ProductEditor {
  const [product, setProduct] = useState(latest);
  const [refused, setRefused] = useState(false);
  const [shopOutdated, setShopOutdated] = useState(false);
  return {
    product,
    outdated: refused || latest.version > product.version,
    shopOutdated,
    refused: () => setRefused(true),
    saved: (next) => {
      setProduct(next);
      if (next.status === 'DRAFT') return; // chưa từng bán: cửa hàng không có gì để làm mới
      refreshShop(next.id).then(
        () => setShopOutdated(false),
        () => setShopOutdated(true),
      );
    },
  };
}

/**
 * Một thao tác sửa. Mỗi phần của trang giữ lỗi của mình, nhưng cả trang chỉ chạy một thao tác một lúc
 * (`busy`): hai thao tác cùng lúc mang cùng `version` thì cái sau bị 409 vì chính mình.
 */
export function useEditProduct() {
  const queryClient = useQueryClient();
  const { product, outdated, saved, refused } = useProductEditor();
  const key = adminCatalogKeys.edits(product.id);
  const running = useIsMutating({ mutationKey: key }) > 0;
  const mutation = useMutation({
    mutationKey: key,
    mutationFn: (edit: (version: number) => Promise<AdminProduct>) => edit(product.version),
    onSuccess: (next) => {
      queryClient.setQueryData(adminCatalogKeys.product(next.id), next);
      saved(next);
      void queryClient.invalidateQueries({ queryKey: adminCatalogKeys.lists });
      void queryClient.invalidateQueries({ queryKey: adminCatalogKeys.stock(next.id) });
    },
    onError: (error) => {
      if (isConflict(error)) refused();
      // có thể đã lưu mà mất câu trả lời: hỏi lại, có bản mới hơn thì `outdated` bật lên
      else if (isUncertain(error)) {
        void queryClient.invalidateQueries({ queryKey: adminCatalogKeys.product(product.id) });
      }
    },
  });
  return {
    run: mutation.mutate,
    reset: mutation.reset,
    saving: mutation.isPending,
    saved: mutation.isSuccess,
    busy: running || outdated,
    // 409 đã có khung báo chung ở đầu trang
    error: mutation.error && !isConflict(mutation.error) ? mutation.error : null,
  };
}
