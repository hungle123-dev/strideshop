import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';

export default function NotFound() {
  return (
    <section className="shell py-24 text-center">
      <h1 className="page-title">{t.notFound.title}</h1>
      <p className="mt-3 text-muted-foreground">{t.notFound.description}</p>
      <Button asChild size="lg" className="mt-8">
        <Link href={routes.home}>{t.notFound.backHome}</Link>
      </Button>
    </section>
  );
}
