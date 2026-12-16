import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { orderingApi } from '../api/ordering.client';
import { StaffOverview } from '../components/staff-overview';

const page = (totalElements: number) => ({
  number: 1,
  size: 20,
  totalElements,
  totalPages: 1,
  numberOfElements: 0,
  content: [],
});

beforeEach(() => vi.restoreAllMocks());

describe('StaffOverview', () => {
  it('mỗi trạng thái đang chờ: đúng số, bấm vào ra danh sách đã lọc', async () => {
    const counts: Record<string, number> = { 'status=PAID': 3, 'status=CONFIRMED_COD': 1200 };
    vi.spyOn(orderingApi, 'staffOrders').mockImplementation(async (q) => page(counts[q] ?? 0));
    renderWithQueryClient(<StaffOverview />);

    const paid = screen.getByRole('link', { name: /Mới, đã trả thẻ/ });
    expect(await within(paid).findByText('3')).toBeInTheDocument();
    expect(paid).toHaveAttribute('href', '/admin/orders?status=PAID');
    expect(await screen.findByText('1.200')).toBeInTheDocument();
    expect(screen.getByText('Không có đơn hàng nào.')).toBeInTheDocument();
  });

  it('không tải được thì hiện dấu gạch, không hiện số 0', async () => {
    vi.spyOn(orderingApi, 'staffOrders').mockRejectedValue(new TypeError('Failed to fetch'));
    renderWithQueryClient(<StaffOverview />);

    expect(await screen.findByRole('button', { name: 'Thử lại' })).toBeInTheDocument();
    expect(screen.getAllByText('—')).toHaveLength(4);
    expect(screen.queryByText('0')).not.toBeInTheDocument();
  });
});
