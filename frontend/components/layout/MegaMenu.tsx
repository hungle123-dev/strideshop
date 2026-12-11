'use client';

import Link from 'next/link';
import type { CategoryNode } from '@/lib/api/types';
import {
  NavigationMenu,
  NavigationMenuContent,
  NavigationMenuItem,
  NavigationMenuLink,
  NavigationMenuList,
  NavigationMenuTrigger,
} from '@/components/ui/navigation-menu';

/**
 * Menu desktop: Men/Women/Kids › Shoes/Clothing › lá. Rê chuột hoặc Enter/Space/↓ trên mục gốc
 * mở bảng, Tab đi qua các link, Esc đóng (Radix NavigationMenu lo `aria-expanded` và phím).
 */
export function MegaMenu({ tree }: { tree: CategoryNode[] }) {
  return (
    <NavigationMenu className="hidden md:flex" aria-label="Danh mục sản phẩm">
      <NavigationMenuList>
        {tree.map((root) => (
          <NavigationMenuItem key={root.id}>
            <NavigationMenuTrigger className="font-heading text-base font-semibold tracking-wide uppercase">
              {root.name}
            </NavigationMenuTrigger>
            <NavigationMenuContent>
              <div className="grid w-[min(90vw,40rem)] grid-cols-2 gap-6 p-4 sm:grid-cols-3">
                {root.children.map((group) => (
                  <div key={group.id}>
                    <NavigationMenuLink asChild>
                      <Link href={`/${group.slug}`} className="font-semibold">
                        {group.name}
                      </Link>
                    </NavigationMenuLink>
                    <ul className="mt-1">
                      {group.children.map((leaf) => (
                        <li key={leaf.id}>
                          <NavigationMenuLink asChild>
                            <Link href={`/${leaf.slug}`} className="text-muted-foreground">
                              {leaf.name}
                            </Link>
                          </NavigationMenuLink>
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
                <div>
                  <NavigationMenuLink asChild>
                    <Link href={`/${root.slug}`} className="font-semibold underline">
                      Tất cả {root.name}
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
