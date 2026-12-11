'use client';

import { ChevronDown, Menu } from 'lucide-react';
import Link from 'next/link';
import { useState } from 'react';
import { routes } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetTrigger } from '@/shared/ui/sheet';
import type { CategoryNode } from '../lib/types';

/** Menu mobile dạng sheet; mỗi cấp là `<details>` nên mở/đóng được bằng bàn phím sẵn. */
export function MobileMenu({ tree }: { tree: CategoryNode[] }) {
  const [open, setOpen] = useState(false);
  const close = () => setOpen(false);

  return (
    <Sheet open={open} onOpenChange={setOpen}>
      <SheetTrigger asChild>
        <Button variant="ghost" size="icon" className="md:hidden" aria-label={t.catalog.openMenu}>
          <Menu className="size-5" />
        </Button>
      </SheetTrigger>
      <SheetContent side="left" className="w-80 overflow-y-auto">
        <SheetHeader>
          <SheetTitle>{t.catalog.menuTitle}</SheetTitle>
        </SheetHeader>
        <ul className="px-4 pb-6">
          {tree.map((root) => (
            <li key={root.id} className="border-b">
              <details className="group">
                <summary className="flex cursor-pointer list-none items-center justify-between py-3 font-heading text-lg font-semibold uppercase">
                  {root.name}
                  <ChevronDown className="size-4 transition group-open:rotate-180" />
                </summary>
                <Link
                  href={routes.category(root.slug)}
                  onClick={close}
                  className="block pb-2 underline"
                >
                  {t.catalog.allOf(root.name)}
                </Link>
                {root.children.map((group) => (
                  <div key={group.id} className="pb-3">
                    <Link
                      href={routes.category(group.slug)}
                      onClick={close}
                      className="block font-semibold"
                    >
                      {group.name}
                    </Link>
                    <ul className="mt-1 ml-3">
                      {group.children.map((leaf) => (
                        <li key={leaf.id}>
                          <Link
                            href={routes.category(leaf.slug)}
                            onClick={close}
                            className="block py-1 text-muted-foreground"
                          >
                            {leaf.name}
                          </Link>
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
              </details>
            </li>
          ))}
        </ul>
      </SheetContent>
    </Sheet>
  );
}
