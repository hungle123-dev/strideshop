import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { AdminProductList } from '../components/admin/product-list';

let search = '';
const push = vi.fn();
vi.mock('next/navigation', () => ({
  useSearchParams: () => new URLSearchParams(search),
  useRouter: () => ({ push }),
}));

const product = {
  id: 'p1',
  name: 'Evo Runner',
  slug: 'evo-runner',
  line: 'PERFORMANCE',
  gender: 'MEN',
  categoryId: 'c1',
  status: 'DRAFT',
  colorwayCount: 2,
  imageUrl: null,
  updatedAt: '2026-12-16T03:00:00Z',
};
const answer = (content: unknown[]) => {
  const fetch = vi.fn(async (_url: string) =>
    Response.json({ number: 1, size: 24, totalElements: content.length, totalPages: 1, content }),
  );
  vi.stubGlobal('fetch', fetch);
  return fetch;
};

beforeEach(() => {
  search = '';
  push.mockClear();
});
afterEach(() => vi.unstubAllGlobals());

it('hiện sản phẩm chưa có ảnh, gọi API theo bộ lọc trên URL', async () => {
  search = 'q=evo&status=DRAFT';
  const fetch = answer([product]);
  renderWithQueryClient(<AdminProductList />);
  expect(await screen.findByRole('link', { name: 'Evo Runner' })).toHaveAttribute(
    'href',
    '/admin/products/p1',
  );
  expect(screen.getByRole('cell', { name: 'Bản nháp' })).toBeInTheDocument();
  expect(screen.getByRole('cell', { name: '16/12/2026 10:00' })).toBeInTheDocument();
  expect(fetch.mock.calls[0][0]).toBe('/api/v1/admin/products?q=evo&status=DRAFT');
});

it('tìm lại thì giữ trạng thái đang lọc và về trang 1; bấm trạng thái thì giữ chữ đang tìm', async () => {
  search = 'q=old&status=PUBLISHED&page=4';
  answer([]);
  renderWithQueryClient(<AdminProductList />);
  expect(screen.getByRole('link', { name: 'Bản nháp' })).toHaveAttribute(
    'href',
    '/admin/products?q=old&status=DRAFT',
  );
  await userEvent.clear(screen.getByLabelText('Tên hoặc mã sản phẩm'));
  await userEvent.type(screen.getByLabelText('Tên hoặc mã sản phẩm'), 'evo');
  await userEvent.click(screen.getByRole('button', { name: 'Tìm' }));
  expect(push).toHaveBeenCalledWith('/admin/products?q=evo&status=PUBLISHED');
});
