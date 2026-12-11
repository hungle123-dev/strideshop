import { describe, expect, it } from 'vitest';
import type { CategoryNode } from '../lib/types';
import { findCategory } from '../lib/category-tree';

const n = (slug: string, children: CategoryNode[] = []): CategoryNode => ({
  id: slug,
  slug,
  name: slug,
  path: slug,
  children,
});
const tree = [n('men', [n('men-shoes', [n('men-shoes-running')])]), n('women')];

describe('findCategory', () => {
  it('trả đường đi từ gốc', () => {
    expect(findCategory(tree, 'men-shoes-running')?.map((c) => c.slug)).toEqual([
      'men',
      'men-shoes',
      'men-shoes-running',
    ]);
    expect(findCategory(tree, 'women')?.map((c) => c.slug)).toEqual(['women']);
  });

  it('slug không có thì null', () => {
    expect(findCategory(tree, 'nope')).toBeNull();
  });
});
