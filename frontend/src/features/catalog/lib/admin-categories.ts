import type { AdminCategory } from './types';

/** Ô chọn danh mục: tên đầy đủ (`Men › Shoes`), vì nhánh nào cũng có "Shoes". API trả cha trước con. */
export function categoryOptions(categories: AdminCategory[]): { id: string; label: string }[] {
  const labels = new Map<string, string>();
  return categories.map(({ id, parentId, name }) => {
    const parent = labels.get(parentId);
    const label = parent ? `${parent} › ${name}` : name;
    labels.set(id, label);
    return { id, label };
  });
}
