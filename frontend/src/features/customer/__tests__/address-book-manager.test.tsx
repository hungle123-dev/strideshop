import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { AddressBookManager } from '../components/address-book-manager';

const address = (id: string, fullName: string, isDefault: boolean) => ({
  id,
  fullName,
  phone: '0901234567',
  line1: '1 Le Loi',
  line2: '',
  ward: 'Phuong Ben Nghe',
  district: '',
  province: 'HCM',
  isDefault,
});
const book = (...addresses: ReturnType<typeof address>[]) => ({
  data: { addresses, maxAddresses: 10 },
});

type Call = { method: string; url: string; body: unknown };

/** `fetch` giả: GET trả `initial`, mỗi lần ghi trả phần tử tiếp theo của `replies`. */
function stubApi(initial: unknown, ...replies: (() => Response)[]) {
  const calls: Call[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET';
      calls.push({ method, url, body: init?.body ? JSON.parse(String(init.body)) : undefined });
      if (method === 'GET') return Response.json(initial);
      return replies.shift()!();
    }),
  );
  return calls;
}

describe('Sổ địa chỉ (CUS-01)', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('sổ trống: thêm địa chỉ đầu tiên, số điện thoại được chuẩn hóa', async () => {
    const calls = stubApi(book(), () =>
      Response.json(book(address('a1', 'An', true)), { status: 201 }),
    );
    renderWithQueryClient(<AddressBookManager />);

    expect(await screen.findByText(/chưa lưu địa chỉ nào/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Thêm địa chỉ' }));
    // Địa chỉ đầu tiên luôn thành mặc định: không hỏi
    expect(screen.queryByLabelText('Đặt làm địa chỉ mặc định')).not.toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'An');
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '+84 90 123 4567');
    await userEvent.type(screen.getByLabelText('Địa chỉ'), '1 Le Loi');
    await userEvent.type(screen.getByLabelText('Phường/Xã'), 'Phuong 1');
    await userEvent.type(screen.getByLabelText('Tỉnh/Thành phố'), 'HCM');
    await userEvent.click(screen.getByRole('button', { name: 'Lưu địa chỉ' }));

    expect(await screen.findByText('Mặc định')).toBeInTheDocument();
    expect(screen.getByText('1 Le Loi, Phuong Ben Nghe, HCM')).toBeInTheDocument();
    expect(calls.at(-1)).toEqual({
      method: 'POST',
      url: expect.stringMatching(/\/me\/addresses$/),
      body: {
        fullName: 'An',
        phone: '0901234567',
        line1: '1 Le Loi',
        line2: '',
        ward: 'Phuong 1',
        district: '',
        province: 'HCM',
        makeDefault: false,
      },
    });
  });

  it('báo lỗi ngay ở form, không gửi gì khi thiếu ô bắt buộc', async () => {
    const calls = stubApi(book());
    renderWithQueryClient(<AddressBookManager />);

    await userEvent.click(await screen.findByRole('button', { name: 'Thêm địa chỉ' }));
    await userEvent.click(screen.getByRole('button', { name: 'Lưu địa chỉ' }));

    expect(await screen.findAllByText(/Vui lòng nhập/)).not.toHaveLength(0);
    expect(calls.filter((c) => c.method !== 'GET')).toHaveLength(0);
  });

  it('đặt địa chỉ khác làm mặc định: gửi lại nguyên nội dung kèm makeDefault', async () => {
    const calls = stubApi(book(address('a1', 'An', true), address('a2', 'Binh', false)), () =>
      Response.json(book(address('a2', 'Binh', true), address('a1', 'An', false))),
    );
    renderWithQueryClient(<AddressBookManager />);

    await userEvent.click(await screen.findByRole('button', { name: 'Đặt làm mặc định' }));

    await waitFor(() =>
      expect(screen.getAllByRole('listitem')[0]).toHaveTextContent(/Binh.*Mặc định/),
    );
    expect(calls.at(-1)).toMatchObject({
      method: 'PUT',
      url: expect.stringMatching(/\/me\/addresses\/a2$/),
      body: { fullName: 'Binh', makeDefault: true },
    });
  });

  it('xóa: hỏi lại, nói trước địa chỉ mặc định sẽ chuyển cho địa chỉ khác', async () => {
    const calls = stubApi(book(address('a1', 'An', true), address('a2', 'Binh', false)), () =>
      Response.json(book(address('a2', 'Binh', true))),
    );
    renderWithQueryClient(<AddressBookManager />);

    await userEvent.click(await screen.findByRole('button', { name: 'Xóa địa chỉ của An' }));
    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent('Địa chỉ cũ nhất còn lại sẽ thành mặc định.');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xóa địa chỉ' }));

    await waitFor(() => expect(screen.queryByText('An')).not.toBeInTheDocument());
    expect(calls.at(-1)).toMatchObject({
      method: 'DELETE',
      url: expect.stringMatching(/\/me\/addresses\/a1$/),
    });
  });

  it('sửa một địa chỉ: form điền sẵn, gửi PUT', async () => {
    const calls = stubApi(book(address('a1', 'An', true)), () =>
      Response.json(book({ ...address('a1', 'An Nguyen', true) })),
    );
    renderWithQueryClient(<AddressBookManager />);

    await userEvent.click(await screen.findByRole('button', { name: 'Sửa địa chỉ của An' }));
    const name = screen.getByLabelText('Họ và tên');
    expect(name).toHaveValue('An');
    await userEvent.clear(name);
    await userEvent.type(name, 'An Nguyen');
    await userEvent.click(screen.getByRole('button', { name: 'Lưu địa chỉ' }));

    expect(await screen.findByText('An Nguyen')).toBeInTheDocument();
    expect(calls.at(-1)).toMatchObject({ method: 'PUT', body: { fullName: 'An Nguyen' } });
  });

  it('sổ đầy: khóa nút thêm và nói vì sao', async () => {
    stubApi(book(...Array.from({ length: 10 }, (_, i) => address(`a${i}`, `Khach ${i}`, i === 0))));
    renderWithQueryClient(<AddressBookManager />);

    expect(await screen.findByRole('button', { name: 'Thêm địa chỉ' })).toBeDisabled();
    expect(screen.getByText(/Sổ đã đủ 10 địa chỉ/)).toBeInTheDocument();
  });

  it('server báo sổ đầy (tab khác vừa thêm): báo lỗi trong form', async () => {
    stubApi(book(address('a1', 'An', true)), () =>
      Response.json(
        { status: 409, code: 'ADDRESS_BOOK_FULL', title: 'Conflict' },
        { status: 409, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    );
    renderWithQueryClient(<AddressBookManager />);

    await userEvent.click(await screen.findByRole('button', { name: 'Thêm địa chỉ' }));
    await userEvent.type(screen.getByLabelText('Họ và tên'), 'Binh');
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '0901234567');
    await userEvent.type(screen.getByLabelText('Địa chỉ'), '2 Le Loi');
    await userEvent.type(screen.getByLabelText('Phường/Xã'), 'Phuong 1');
    await userEvent.type(screen.getByLabelText('Tỉnh/Thành phố'), 'HCM');
    await userEvent.click(screen.getByRole('button', { name: 'Lưu địa chỉ' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Sổ đã đủ địa chỉ');
  });
});
