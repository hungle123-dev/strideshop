import type { Metadata } from 'next';
import { CatalogOverview } from '@/features/catalog/admin';
import { StaffOverview } from '@/features/ordering';
import { t } from '@/shared/i18n';
import { StaffGuide } from './staff-guide';

export const metadata: Metadata = { title: t.staff.overview.title };

/** Trang đầu của khu quản trị: việc đang chờ và đơn mới nhất; admin có thêm số sản phẩm. */
export default function AdminHomePage() {
  return (
    <div className="space-y-8">
      <div>
        <h1 className="page-title">{t.staff.overview.title}</h1>
        <p className="mt-1 text-sm text-muted-foreground">{t.staff.overview.intro}</p>
      </div>
      <StaffOverview />
      <CatalogOverview />
      <StaffGuide />
    </div>
  );
}
