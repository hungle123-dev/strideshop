import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { EMPTY_FILTERS } from '@/lib/filters';
import { FilterProvider } from './FilterContext';
import { MobileFilters } from './MobileFilters';

const push = vi.fn();
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push }),
  usePathname: () => '/men-shoes',
}));

const options = { gender: [], line: [], sport: [], color: ['black', 'white'], size: [] };

function renderSheet() {
  const fetchMock = vi.fn(async (url: string) =>
    Response.json({ totalElements: url.includes('color=black') ? 196 : 895, content: [] }),
  );
  vi.stubGlobal('fetch', fetchMock);
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <FilterProvider filters={EMPTY_FILTERS}>
        <MobileFilters category="men-shoes" options={options} />
      </FilterProvider>
    </QueryClientProvider>,
  );
  return fetchMock;
}

describe('MobileFilters', () => {
  beforeEach(() => push.mockClear());
  afterEach(() => vi.unstubAllGlobals());

  it('chọn trong sheet chỉ đếm lại, "Xem N sản phẩm" mới đổi URL', async () => {
    const fetchMock = renderSheet();
    expect(fetchMock).not.toHaveBeenCalled(); // sheet đóng thì không đếm

    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    expect(await screen.findByRole('button', { name: 'Xem 895 sản phẩm' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('checkbox', { name: 'Đen' }));
    expect(await screen.findByRole('button', { name: 'Xem 196 sản phẩm' })).toBeInTheDocument();
    expect(push).not.toHaveBeenCalled();
    expect(fetchMock).toHaveBeenLastCalledWith(
      expect.stringContaining('color=black&category=men-shoes&page=1&pageSize=1'),
      expect.anything(),
    );

    await userEvent.click(screen.getByRole('button', { name: 'Xem 196 sản phẩm' }));
    expect(push).toHaveBeenCalledWith('/men-shoes?color=black', { scroll: false });
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });

  it('đóng sheet không áp dụng thì bỏ bản nháp', async () => {
    renderSheet();
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Đen' }));
    await userEvent.keyboard('{Escape}');
    await userEvent.click(screen.getByRole('button', { name: 'Lọc' }));

    expect(await screen.findByRole('checkbox', { name: 'Đen' })).not.toBeChecked();
    expect(push).not.toHaveBeenCalled();
  });
});
