import type { MetadataRoute } from 'next';
import { siteUrl } from '@/lib/seo';

/** robots.txt (WEB-07): giỏ hàng và API không cần index. */
export default function robots(): MetadataRoute.Robots {
  return {
    rules: { userAgent: '*', allow: '/', disallow: ['/cart', '/api/'] },
    sitemap: `${siteUrl()}/sitemap.xml`,
  };
}
