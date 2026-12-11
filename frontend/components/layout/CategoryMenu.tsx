import { connection } from 'next/server';
import { getCategoryTree } from '@/lib/api/catalog';
import { MegaMenu } from './MegaMenu';
import { MobileMenu } from './MobileMenu';

/**
 * Menu danh mục trong header (Server Component). `connection()` dời việc gọi API sang lúc có
 * request, để `next build` không cần backend; kết quả vẫn được cache 300 s ở `getCategoryTree`.
 * API lỗi thì header vẫn hiện, chỉ thiếu menu.
 */
export async function CategoryMenu() {
  await connection();
  let tree;
  try {
    tree = await getCategoryTree();
  } catch (error) {
    console.error('category tree unavailable', error);
    return null;
  }
  return (
    <>
      <MobileMenu tree={tree} />
      <MegaMenu tree={tree} />
    </>
  );
}
