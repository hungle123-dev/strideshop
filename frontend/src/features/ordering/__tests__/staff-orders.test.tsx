import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { StaffOrder } from '../components/staff-order';
import { StaffOrderList } from '../components/staff-order-list';
import { parseStaffFilter, staffFilterQuery } from '../lib/staff-filter';
import type { OrderStatus, StaffOrderDetail, StaffOrderSummary, StaffStep } from '../lib/types';
import { ORDER_NUMBER, json, order, problem, spaces } from './order-fixtures';

let search = '';
const push = vi.fn();
vi.mock('next/navigation', () => ({
  useSearchParams: () => new URLSearchParams(search),
  useRouter: () => ({ push }),
}));

beforeEach(() => {
  search = '';
  push.mockClear();
});
afterEach(() => vi.unstubAllGlobals());

const detail = (
  status: OrderStatus,
  nextSteps: StaffStep[],
  over: Partial<StaffOrderDetail> = {},
  paymentMethod: 'CARD' | 'COD' = 'COD',
): StaffOrderDetail => ({
  order: order(status, paymentMethod),
  trackingNo: '',
  history: [
    { status: 'PENDING_PAYMENT', at: '2026-12-12T10:00:00Z', byStaff: false, note: 'placed' },
  ],
  nextSteps,
  ...over,
});

/** `GET` trả lần lượt từng đơn trong `views` (lần cuối lặp lại), `POST` trả `onPost`. */
function stubOrder(views: StaffOrderDetail[], onPost: () => Response | Promise<Response>) {
  let reads = 0;
  const fetch = vi.fn(async (_url: string, init?: RequestInit) =>
    init?.method === 'POST' ? onPost() : json(views[Math.min(reads++, views.length - 1)]),
  );
  vi.stubGlobal('fetch', fetch);
  const bodies = () =>
    fetch.mock.calls
      .filter(([, init]) => init?.method === 'POST')
      .map(([, init]) => JSON.parse(String(init?.body)));
  return { fetch, bodies };
}

const open = () => renderWithQueryClient(<StaffOrder orderNumber={ORDER_NUMBER} />);
const click = async (name: string) => userEvent.click(await screen.findByRole('button', { name }));

describe('Lọc đơn ↔ URL (WEB-16)', () => {
  const parse = (query: string) => parseStaffFilter(new URLSearchParams(query));

  it('đọc rồi ghi lại ra đúng URL; trang 1 và ô trống thì bỏ', () => {
    const query = 'status=PAID&from=2026-12-15&to=2026-12-16&page=3';
    expect(staffFilterQuery(parse(query))).toBe(query);
    expect(staffFilterQuery(parse('status=&from=&to=&page=1'))).toBe('');
  });

  it.each(['status=HACK', 'from=16-12-2026', 'from=2026-02-31', 'to=2026-13-01', 'page=-2'])(
    '%s không hợp lệ thì coi như không lọc, API không phải trả 400',
    (query) => expect(staffFilterQuery(parse(query))).toBe(''),
  );
});

describe('Danh sách đơn cho staff (WEB-16)', () => {
  const summary: StaffOrderSummary = {
    orderNumber: ORDER_NUMBER,
    status: 'PROCESSING',
    paymentMethod: 'COD',
    placedAt: '2026-12-12T10:05:00Z',
    total: { amount: 930000, currency: 'VND' },
    email: 'guest@example.com',
    recipientName: 'Nguyen Van A',
    totalQuantity: 3,
  };
  const stubList = (content: StaffOrderSummary[], totalElements: number, totalPages: number) => {
    const fetch = vi.fn(async (_url: string) =>
      Response.json({
        number: 1,
        size: 20,
        totalElements,
        totalPages,
        numberOfElements: content.length,
        content,
      }),
    );
    vi.stubGlobal('fetch', fetch);
    return fetch;
  };

  it('gọi API theo bộ lọc trên URL; mỗi đơn một dòng, không hiện email; sang trang giữ bộ lọc', async () => {
    search = 'status=PROCESSING&from=2026-12-12&page=2';
    const fetch = stubList([summary], 45, 3);
    renderWithQueryClient(<StaffOrderList />);

    const link = await screen.findByRole('link', { name: ORDER_NUMBER });
    expect(link).toHaveAttribute('href', `/admin/orders/${ORDER_NUMBER}`);
    expect(fetch.mock.calls[0][0]).toBe(
      '/api/v1/admin/orders?status=PROCESSING&from=2026-12-12&page=2',
    );
    const row = spaces(link.closest('tr')?.textContent ?? '');
    expect(row).toContain('12/12/2026 17:05');
    expect(row).toContain('Nguyen Van A');
    expect(row).toContain('930.000 ₫');
    expect(row).toContain('Đang chuẩn bị hàng');
    expect(screen.queryByText(/guest@example.com/)).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Đang chuẩn bị hàng' })).toHaveAttribute(
      'aria-current',
      'page',
    );
    expect(screen.getByLabelText('Từ ngày')).toHaveValue('2026-12-12');
    expect(screen.getByRole('link', { name: 'Trang 3' })).toHaveAttribute(
      'href',
      '/admin/orders?status=PROCESSING&from=2026-12-12&page=3',
    );
  });

  it('bấm một trạng thái: giữ khoảng ngày, về trang 1', () => {
    search = 'status=PROCESSING&from=2026-12-12&page=2';
    stubList([summary], 45, 3);
    renderWithQueryClient(<StaffOrderList />);

    expect(screen.getByRole('link', { name: 'Mới, đã trả thẻ' })).toHaveAttribute(
      'href',
      '/admin/orders?status=PAID&from=2026-12-12',
    );
    expect(screen.getByRole('link', { name: 'Tất cả' })).toHaveAttribute(
      'href',
      '/admin/orders?from=2026-12-12',
    );
  });

  it('trạng thái hiếm chỉ có trên URL vẫn hiện là đang lọc', () => {
    search = 'status=RETURNED';
    stubList([], 0, 0);
    renderWithQueryClient(<StaffOrderList />);
    expect(screen.getByRole('link', { current: 'page' })).toHaveTextContent('Đã trả hàng');
  });

  it('lọc theo ngày thì giữ trạng thái và về trang 1; xóa lọc là link về danh sách đầy đủ', async () => {
    search = 'status=PROCESSING&page=2';
    stubList([summary], 45, 3);
    renderWithQueryClient(<StaffOrderList />);

    await userEvent.type(screen.getByLabelText('Đến ngày'), '2026-12-16');
    await click('Lọc theo ngày');

    expect(push).toHaveBeenCalledExactlyOnceWith('/admin/orders?status=PROCESSING&to=2026-12-16');
    expect(screen.getByRole('link', { name: 'Xóa lọc' })).toHaveAttribute('href', '/admin/orders');
  });

  it('"Từ ngày" sau "Đến ngày" thì báo, không gọi', async () => {
    stubList([], 0, 0);
    renderWithQueryClient(<StaffOrderList />);

    await userEvent.type(screen.getByLabelText('Từ ngày'), '2026-12-17');
    await userEvent.type(screen.getByLabelText('Đến ngày'), '2026-12-16');
    await click('Lọc theo ngày');

    expect(screen.getByRole('alert')).toHaveTextContent('"Từ ngày" phải trước');
    expect(push).not.toHaveBeenCalled();
  });

  it('không có đơn khớp thì nói rõ; trang quá cuối thì mời về trang đầu của bộ lọc đó', async () => {
    stubList([], 0, 0);
    const { unmount } = renderWithQueryClient(<StaffOrderList />);
    expect(await screen.findByText('Không có đơn hàng nào.')).toBeInTheDocument();
    unmount();

    search = 'status=PAID&page=99';
    stubList([], 3, 1);
    renderWithQueryClient(<StaffOrderList />);
    expect(await screen.findByRole('link', { name: 'Về trang đầu' })).toHaveAttribute(
      'href',
      '/admin/orders?status=PAID',
    );
  });
});

describe('Xử lý đơn (WEB-16)', () => {
  it('hiện liên hệ, mã vận đơn, ai làm, lý do hủy; không lộ ghi chú máy ghi', async () => {
    stubOrder(
      [
        detail('CANCELLED', [], {
          trackingNo: 'VN42',
          history: [
            { status: 'CONFIRMED_COD', at: '2026-12-12T10:00:00Z', byStaff: false, note: 'cod' },
            { status: 'PROCESSING', at: '2026-12-12T11:00:00Z', byStaff: true, note: 'picking' },
            { status: 'CANCELLED', at: '2026-12-13T11:00:00Z', byStaff: true, note: 'Hàng rách' },
          ],
        }),
      ],
      () => json({}),
    );
    open();

    expect(await screen.findByText('VN42')).toBeInTheDocument();
    expect(screen.getByText('guest@example.com')).toBeInTheDocument();
    const steps = within(screen.getByRole('region', { name: 'Lịch sử đơn hàng' }))
      .getAllByRole('listitem')
      .map((li) => li.textContent);
    expect(steps[0]).not.toContain('nhân viên');
    expect(steps[1]).toContain('Đang chuẩn bị hàng · nhân viên');
    expect(steps[1]).not.toContain('picking');
    expect(steps[2]).toContain('Lý do: Hàng rách');
  });

  it('chỉ có nút của những bước server cho phép', async () => {
    stubOrder([detail('SHIPPED', ['DELIVERED', 'CANCELLED'])], () => json({}));
    open();

    expect(await screen.findByRole('button', { name: 'Đã giao tới khách' })).toBeInTheDocument();
    expect(screen.getAllByRole('button').map((button) => button.textContent)).toEqual([
      'Đã giao tới khách',
      'Hủy đơn hàng',
    ]);
  });

  it.each([
    ['PROCESSING', 'Chuẩn bị hàng', /nhập mã vận đơn/],
    ['DELIVERED', 'Đã giao', /Đơn đã xong/],
  ] as const)('đơn %s: chỉ ra đang ở bước "%s" và việc tiếp theo', async (status, step, hint) => {
    stubOrder([detail(status, [])], () => json({}));
    open();
    const progress = within(await screen.findByRole('list', { name: 'Đơn đang tới đâu' }));
    expect(progress.getByRole('listitem', { current: 'step' })).toHaveTextContent(step);
    expect(screen.getByText(hint)).toBeInTheDocument();
  });

  it('đơn đã hủy: không vẽ tiến độ, nói là không cần làm gì', async () => {
    stubOrder([detail('CANCELLED', [])], () => json({}));
    open();
    expect(await screen.findByText(/Đơn đã đóng/)).toBeInTheDocument();
    expect(screen.queryByRole('list', { name: 'Đơn đang tới đâu' })).not.toBeInTheDocument();
  });

  it('đơn chờ trả tiền: không có nút, nói vì sao', async () => {
    stubOrder([detail('PENDING_PAYMENT', [], {}, 'CARD')], () => json({}));
    open();

    expect(await screen.findByText(/Đơn đang chờ khách trả tiền/)).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('bắt đầu chuẩn bị hàng: bấm là chạy, xong thì đơn và các nút đổi theo', async () => {
    const { fetch, bodies } = stubOrder(
      [
        detail('CONFIRMED_COD', ['PROCESSING', 'CANCELLED']),
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
      ],
      () => json(order('PROCESSING', 'COD')),
    );
    open();

    await click('Bắt đầu chuẩn bị hàng');

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Đã chuyển đơn sang "Đang chuẩn bị hàng".',
    );
    expect(screen.getByRole('button', { name: 'Giao cho vận chuyển' })).toBeEnabled();
    expect(bodies()).toEqual([{ from: 'CONFIRMED_COD', to: 'PROCESSING' }]);
    expect(
      fetch.mock.calls.some(([url]) => url === `/api/v1/admin/orders/${ORDER_NUMBER}/transitions`),
    ).toBe(true);
  });

  it('giao vận chuyển: con trỏ vào ô mã vận đơn, để trống thì không gửi; gửi thì bỏ khoảng trắng', async () => {
    const { bodies } = stubOrder(
      [
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
        detail('SHIPPED', ['DELIVERED', 'CANCELLED'], { trackingNo: 'VN42' }),
      ],
      () => json(order('SHIPPED', 'COD')),
    );
    open();

    await click('Giao cho vận chuyển');
    expect(screen.getByLabelText('Mã vận đơn')).toHaveFocus();
    await userEvent.type(screen.getByLabelText('Mã vận đơn'), '  ');
    await click('Xác nhận đã gửi');
    expect(screen.getByRole('alert')).toHaveTextContent('Vui lòng nhập mã vận đơn.');
    expect(bodies()).toHaveLength(0);

    await userEvent.type(screen.getByLabelText('Mã vận đơn'), 'VN42{Enter}');
    expect(await screen.findByText('VN42')).toBeInTheDocument();
    expect(bodies()).toEqual([{ from: 'PROCESSING', to: 'SHIPPED', trackingNo: 'VN42' }]);
  });

  it('xác nhận đã giao đơn COD: nhắc là khách phải trả tiền rồi; quay lại thì không gửi gì', async () => {
    const { bodies } = stubOrder([detail('SHIPPED', ['DELIVERED', 'CANCELLED'])], () => json({}));
    open();

    await click('Đã giao tới khách');
    expect(screen.getByRole('alertdialog')).toHaveTextContent('khách đã nhận hàng và trả tiền');
    await click('Quay lại');

    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument());
    expect(bodies()).toHaveLength(0);
  });

  it.each([
    ['PROCESSING', 'COD', 'Khách chưa trả tiền'],
    ['PAID', 'CARD', 'Tiền được hoàn về thẻ của khách.'],
    ['SHIPPED', 'COD', 'Chỉ hủy khi hàng giao không thành đã về tới kho'],
  ] as const)('hủy đơn %s (%s): nói trước "%s"', async (status, method, text) => {
    stubOrder([detail(status, ['CANCELLED'], {}, method)], () => json({}));
    open();

    await click('Hủy đơn hàng');
    expect(screen.getByRole('alertdialog')).toHaveTextContent(text);
  });

  it('người khác vừa đổi đơn (409): tải lại, nói đơn đang ở đâu, nút theo trạng thái mới', async () => {
    const { bodies } = stubOrder(
      [
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
        detail('SHIPPED', ['DELIVERED', 'CANCELLED']),
      ],
      () => problem(409, 'CONCURRENT_MODIFICATION'),
    );
    open();

    await click('Hủy đơn hàng');
    await userEvent.type(screen.getByLabelText('Lý do hủy'), 'Hết hàng');
    await click('Hủy đơn');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Đơn vừa bị người khác thay đổi, hiện là "Đang giao hàng".',
    );
    expect(screen.getByRole('button', { name: 'Đã giao tới khách' })).toBeEnabled();
    expect(bodies()).toEqual([{ from: 'PROCESSING', to: 'CANCELLED', reason: 'Hết hàng' }]);
  });

  it('đơn đổi ngầm lúc hộp thoại đang mở: vẫn gửi trạng thái nhân viên đã đọc, để server từ chối', async () => {
    const { bodies } = stubOrder(
      [
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
        detail('SHIPPED', ['DELIVERED', 'CANCELLED']),
      ],
      () => problem(409, 'CONCURRENT_MODIFICATION'),
    );
    const { client } = open();

    await click('Hủy đơn hàng');
    await act(() => client.invalidateQueries());
    expect(screen.getByRole('alertdialog')).not.toHaveTextContent('đã về tới kho');
    await userEvent.type(screen.getByLabelText('Lý do hủy'), 'Hết hàng');
    await click('Hủy đơn');

    expect(await screen.findByRole('alert')).toHaveTextContent('hiện là "Đang giao hàng"');
    expect(bodies()).toEqual([{ from: 'PROCESSING', to: 'CANCELLED', reason: 'Hết hàng' }]);
  });

  it('lỗi 500: báo chưa chuyển được, mở lại hộp thoại thì chữ đã gõ vẫn còn', async () => {
    stubOrder([detail('PROCESSING', ['SHIPPED', 'CANCELLED'])], () =>
      problem(500, 'INTERNAL_ERROR'),
    );
    open();

    await click('Giao cho vận chuyển');
    await userEvent.type(screen.getByLabelText('Mã vận đơn'), 'VN42');
    await click('Xác nhận đã gửi');

    expect(await screen.findByRole('alert')).toHaveTextContent('Chưa chuyển được đơn.');
    await click('Giao cho vận chuyển');
    expect(screen.getByLabelText('Mã vận đơn')).toHaveValue('VN42');
  });

  it('mất mạng nhưng server đã chuyển xong: không báo hỏng', async () => {
    stubOrder(
      [
        detail('CONFIRMED_COD', ['PROCESSING', 'CANCELLED']),
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
      ],
      () => Promise.reject(new TypeError('Failed to fetch')),
    );
    open();

    await click('Bắt đầu chuẩn bị hàng');

    expect(await screen.findByRole('status')).toHaveTextContent('Đã chuyển đơn');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('đang chuyển thì mọi nút bị khóa', async () => {
    let answer: (response: Response) => void = () => {};
    const { bodies } = stubOrder(
      [
        detail('CONFIRMED_COD', ['PROCESSING', 'CANCELLED']),
        detail('PROCESSING', ['SHIPPED', 'CANCELLED']),
      ],
      () => new Promise<Response>((resolve) => (answer = resolve)),
    );
    open();

    await click('Bắt đầu chuẩn bị hàng');
    await waitFor(() =>
      screen.getAllByRole('button').forEach((button) => expect(button).toBeDisabled()),
    );
    answer(json(order('PROCESSING', 'COD')));
    await screen.findByRole('status');
    expect(bodies()).toHaveLength(1);
  });

  it('mã không có (404): nói không có đơn, không mời thử lại', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => problem(404, 'ORDER_NOT_FOUND')),
    );
    open();

    expect(await screen.findByText('Không có đơn hàng nào mang mã này.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Thử lại' })).not.toBeInTheDocument();
  });
});
