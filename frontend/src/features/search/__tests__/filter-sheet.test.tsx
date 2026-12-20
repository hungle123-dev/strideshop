import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { FilterSheet } from '../components/filter-sheet';
import { FilterProvider } from '../components/filter-context';
import { EMPTY_FILTERS } from '../lib/filters';
import type { ListingScope } from '../lib/listing-urls';

const push = vi.fn();
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push }),
}));

const options = { gender: ['men'], line: [], sport: [], color: ['black', 'white'], size: ['42'] };

function renderSheet(scope: ListingScope = { category: 'men-shoes' }, failFacets = false) {
  const fetchMock = vi.fn(async (url: string) => {
    const total = url.includes('color=black') ? 196 : 895;
    if (url.includes('/products/facets')) {
      if (failFacets) return new Response(null, { status: 503 });
      return Response.json({
        data: {
          gender: [{ value: 'MEN', count: total }],
          line: [],
          sport: [],
          size: [],
          color: [
            { value: 'black', count: 196 },
            { value: 'white', count: 699 },
          ],
        },
      });
    }
    return Response.json({ totalElements: total, content: [] });
  });
  vi.stubGlobal('fetch', fetchMock);
  renderWithQueryClient(
    <FilterProvider scope={scope} filters={EMPTY_FILTERS}>
      <FilterSheet options={options} />
    </FilterProvider>,
  );
  return fetchMock;
}

describe('FilterSheet', () => {
  beforeEach(() => push.mockClear());
  afterEach(() => vi.unstubAllGlobals());

  it('chọn trong sheet chỉ đếm lại, "Xem N sản phẩm" mới đổi URL', async () => {
    const fetchMock = renderSheet();
    expect(fetchMock).not.toHaveBeenCalled(); // sheet đóng thì không đếm

    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    expect(await screen.findByRole('button', { name: 'Xem 895 sản phẩm' })).toBeInTheDocument();

    await userEvent.click(await screen.findByRole('checkbox', { name: 'Đen (196)' }));
    expect(await screen.findByRole('button', { name: 'Xem 196 sản phẩm' })).toBeInTheDocument();
    expect(push).not.toHaveBeenCalled();
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringContaining('color=black&category=men-shoes&page=1&pageSize=1'),
      expect.anything(),
    );

    await userEvent.click(screen.getByRole('button', { name: 'Xem 196 sản phẩm' }));
    expect(push).toHaveBeenCalledWith('/categories/men-shoes?color=black', { scroll: false });
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });

  it('đóng sheet không áp dụng thì bỏ bản nháp', async () => {
    renderSheet();
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Đen (196)' }));
    await userEvent.keyboard('{Escape}');
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));

    expect(await screen.findByRole('checkbox', { name: 'Đen (196)' })).not.toBeChecked();
    expect(push).not.toHaveBeenCalled();
  });

  it('đếm theo từ khóa và bản nháp, giá trị vắng là 0, giữ được lựa chọn khác cùng nhóm', async () => {
    const fetchMock = renderSheet({ q: 'giay den' });
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    expect(await screen.findByRole('checkbox', { name: 'Nam (895)' })).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: '42 (0)' }).closest('label')).toHaveClass(
      'text-muted-foreground',
    );
    await userEvent.click(screen.getByRole('checkbox', { name: 'Đen (196)' }));
    expect(await screen.findByRole('checkbox', { name: 'Nam (196)' })).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: 'Trắng (699)' })).toBeEnabled();
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/products/facets?color=black&q=giay+den',
      expect.anything(),
    );
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/products?color=black&q=giay+den&page=1&pageSize=1',
      expect.anything(),
    );
    expect(push).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole('button', { name: 'Xem 196 sản phẩm' }));
    expect(push).toHaveBeenCalledWith('/search?q=giay+den&color=black', { scroll: false });
  });

  it('facet lỗi vẫn lọc được và không hiện số 0 giả', async () => {
    renderSheet({ q: 'aero' }, true);
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await screen.findByRole('button', { name: 'Xem 895 sản phẩm' });
    await userEvent.click(screen.getByRole('checkbox', { name: 'Đen' }));
    expect(await screen.findByRole('button', { name: 'Xem 196 sản phẩm' })).toBeEnabled();
  });
});
