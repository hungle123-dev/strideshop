'use client';

import Link from 'next/link';
import {
  NavigationMenu,
  NavigationMenuContent,
  NavigationMenuItem,
  NavigationMenuLink,
  NavigationMenuList,
  NavigationMenuTrigger,
} from '@/shared/ui/navigation-menu';
import { routes, withQuery } from '@/shared/lib/routes';
import { t } from '@/shared/i18n';
import type { CategoryNode } from '../lib/types';

const featuredLinks = (slug: string) => [
  { label: t.catalog.topSellers, href: withQuery(routes.category(slug), 'sort=top_sellers') },
  { label: t.catalog.onSale, href: withQuery(routes.category(slug), 'onSale=true') },
];

/**
 * Menu desktop: Men/Women/Kids › Shoes/Clothing › lá. Rê chuột hoặc Enter/Space/↓ trên mục gốc
 * mở bảng, Tab đi qua các link, Esc đóng (Radix NavigationMenu lo `aria-expanded` và phím).
 */
export function MegaMenu({ tree }: { tree: CategoryNode[] }) {
  return (
    <NavigationMenu className="hidden md:flex" aria-label={t.catalog.menuLabel}>
      <NavigationMenuList>
        {tree.map((root) => (
          <NavigationMenuItem key={root.id}>
            <NavigationMenuTrigger className="text-sm font-medium">
              {root.name}
            </NavigationMenuTrigger>
            <NavigationMenuContent>
              <div className="grid w-[min(90vw,40rem)] grid-cols-2 gap-6 p-4 sm:grid-cols-3">
                {root.children.map((group) => (
                  <div key={group.id}>
                    <NavigationMenuLink asChild>
                      <Link href={routes.category(group.slug)} className="font-semibold">
                        {group.name}
                      </Link>
                    </NavigationMenuLink>
                    <ul className="mt-1">
                      {group.children.map((leaf) => (
                        <li key={leaf.id}>
                          <NavigationMenuLink asChild>
                            <Link
                              href={routes.category(leaf.slug)}
                              className="text-muted-foreground"
                            >
                              {leaf.name}
                            </Link>
                          </NavigationMenuLink>
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
                <div className="rounded-xl bg-muted p-3">
                  <p className="p-2 text-sm font-medium text-muted-foreground">
                    {t.catalog.featured}
                  </p>
                  {featuredLinks(root.slug).map(({ label, href }) => (
                    <NavigationMenuLink asChild key={href}>
                      <Link href={href}>{label}</Link>
                    </NavigationMenuLink>
                  ))}
                  <NavigationMenuLink asChild>
                    <Link href={routes.category(root.slug)} className="font-semibold underline">
                      {t.catalog.allOf(root.name)}
                    </Link>
                  </NavigationMenuLink>
                </div>
              </div>
            </NavigationMenuContent>
          </NavigationMenuItem>
        ))}
      </NavigationMenuList>
    </NavigationMenu>
  );
}
