import Link from 'next/link';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';

export default function NotFound() {
  return (
    <section className="mx-auto max-w-7xl px-4 py-24 text-center">
      <h1 className="font-heading text-4xl font-bold uppercase">{t.notFound.title}</h1>
      <p className="mt-3 text-muted-foreground">{t.notFound.description}</p>
      <Link href={routes.home} className="mt-6 inline-block underline">
        {t.notFound.backHome}
      </Link>
    </section>
  );
}
