import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { MegaMenu } from '../components/mega-menu';
import type { CategoryNode } from '../lib/types';

const node = (slug: string, name: string, children: CategoryNode[] = []): CategoryNode => ({
  id: slug,
  slug,
  name,
  path: slug.replaceAll('-', '/'),
  children,
});

const tree = [
  node('men', 'Nam', [
    node('men-shoes', 'Shoes', [node('men-shoes-running', 'Running')]),
    node('men-clothing', 'Clothing', [node('men-clothing-tops', 'Tops')]),
  ]),
  node('women', 'Women', [node('women-shoes', 'Shoes', [node('women-shoes-running', 'Running')])]),
];

describe('MegaMenu', () => {
  it('mở và đóng bằng bàn phím, aria-expanded đúng', async () => {
    const user = userEvent.setup();
    render(<MegaMenu tree={tree} />);
    const men = screen.getByRole('button', { name: 'Nam' });
    expect(men).toHaveAttribute('aria-expanded', 'false');

    await user.tab();
    expect(men).toHaveFocus();
    await user.keyboard('{Enter}');

    expect(men).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('link', { name: 'Running' })).toHaveAttribute(
      'href',
      '/categories/men-shoes-running',
    );
    expect(screen.getByRole('link', { name: 'Tất cả đồ nam' })).toHaveAttribute(
      'href',
      '/categories/men',
    );

    await user.keyboard('{Escape}');
    expect(men).toHaveAttribute('aria-expanded', 'false');
  });

  it('Tab từ mục gốc đang mở đi vào các link của bảng', async () => {
    const user = userEvent.setup();
    render(<MegaMenu tree={tree} />);

    await user.tab();
    await user.keyboard('{Enter}');
    await user.tab();

    expect(screen.getByRole('link', { name: 'Shoes' })).toHaveFocus();
  });
});
