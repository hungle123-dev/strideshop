import { notFound } from 'next/navigation';

// Đích rewrite của Proxy. Dùng chung giao diện 404 và noindex của shop.
export default function MissingPage() {
  notFound();
}
