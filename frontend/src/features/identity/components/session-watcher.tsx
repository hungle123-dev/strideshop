'use client';

import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { reload } from '@/shared/lib/browser';
import {
  accountId,
  currentToken,
  sessionState,
  subscribeSession,
  watchOtherTabs,
} from '@/shared/lib/session';

/**
 * Đặt một lần ở gốc app, không vẽ gì (WEB-12). Trang vừa mở thì xin lại phiên. Người dùng đổi (đăng
 * nhập, hết phiên, tab khác đăng nhập) thì `resetQueries`: xóa mọi dữ liệu đã tải của người trước và
 * tải lại những gì đang hiện trên màn hình.
 */
export function SessionWatcher() {
  const queryClient = useQueryClient();

  useEffect(() => {
    let last = sessionState();
    const unsubscribe = subscribeSession(() => {
      const previous = last;
      last = sessionState();
      // `unknown` → biết là ai: chưa có dữ liệu của ai để xóa, apiFetch chờ biết rồi mới gửi.
      if (previous.status !== 'unknown' && accountId(previous) !== accountId(last)) {
        void queryClient.resetQueries();
      }
    });
    const unwatch = watchOtherTabs(reload);
    currentToken().catch(() => {}); // backend lỗi: request sau tự thử lại
    return () => {
      unsubscribe();
      unwatch();
    };
  }, [queryClient]);

  return null;
}
