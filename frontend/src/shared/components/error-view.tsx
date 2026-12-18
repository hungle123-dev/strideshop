'use client';

import Link from 'next/link';
import { useEffect } from 'react';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { Button } from '@/shared/ui/button';

/**
 * Trang lỗi chung (REV-07, U-5): backend lỗi lúc dựng trang (danh mục, sản phẩm…) thì khách thấy câu
 * tiếng Việt và nút thử lại, không phải trang lỗi mặc định tiếng Anh của Next. Lỗi gốc chỉ ghi ra
 * console; chi tiết (có thể chứa dữ liệu) không hiện cho khách.
 */
export function ErrorView({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  useEffect(() => {
    console.error(error);
  }, [error]);
  return (
    <section className="shell py-24 text-center" role="alert">
      <h1 className="page-title">{t.errorPage.title}</h1>
      <p className="mt-3 text-muted-foreground">{t.errorPage.description}</p>
      <div className="mt-8 flex flex-wrap justify-center gap-3">
        <Button size="lg" onClick={reset}>
          {t.errorPage.retry}
        </Button>
        <Button asChild size="lg" variant="outline">
          <Link href={routes.home}>{t.errorPage.home}</Link>
        </Button>
      </div>
    </section>
  );
}
