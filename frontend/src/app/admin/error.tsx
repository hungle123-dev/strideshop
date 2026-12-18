'use client';

import { ErrorView } from '@/shared/components/error-view';

export default function AdminError(props: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return <ErrorView {...props} />;
}
