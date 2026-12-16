import { t } from '@/shared/i18n';
import { Badge, type BadgeTone } from '@/shared/ui/badge';
import type { ProductStatus } from '../../lib/types';

const TONES: Record<ProductStatus, BadgeTone> = {
  DRAFT: 'waiting',
  PUBLISHED: 'done',
  ARCHIVED: 'neutral',
};

export function ProductStatusBadge({ status }: { status: ProductStatus }) {
  return <Badge tone={TONES[status]}>{t.staff.products.statuses[status]}</Badge>;
}
