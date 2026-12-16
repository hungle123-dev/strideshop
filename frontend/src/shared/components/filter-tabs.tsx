import Link from 'next/link';

/** Lọc bằng một cú bấm. Là link nên mở tab mới, bấm Back, gửi cho người khác đều được. */
export function FilterTabs({
  label,
  tabs,
}: {
  label: string;
  tabs: { label: string; href: string; active: boolean }[];
}) {
  return (
    <nav aria-label={label}>
      <ul className="flex flex-wrap gap-1.5">
        {tabs.map((tab) => (
          <li key={tab.href}>
            <Link
              href={tab.href}
              aria-current={tab.active ? 'page' : undefined}
              className="inline-flex h-9 items-center rounded-lg bg-card px-3.5 text-sm font-medium shadow-card hover:bg-muted aria-[current=page]:bg-foreground aria-[current=page]:text-background"
            >
              {tab.label}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
