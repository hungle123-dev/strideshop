import type { MetadataRoute } from 'next';
import { routes } from '@/shared/lib/routes';
import { siteUrl } from '@/shared/lib/site';

/** robots.txt (WEB-07): giỏ hàng và API không cần index. */
export default function robots(): MetadataRoute.Robots {
  return {
    rules: { userAgent: '*', allow: '/', disallow: [routes.cart, '/api/'] },
    sitemap: `${siteUrl()}/sitemap.xml`,
  };
}
