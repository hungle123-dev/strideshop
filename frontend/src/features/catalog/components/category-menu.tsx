import { connection } from 'next/server';
import { getCategoryTree } from '../api/catalog.server';
import { MegaMenu } from './mega-menu';
import { MobileMenu } from './mobile-menu';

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
