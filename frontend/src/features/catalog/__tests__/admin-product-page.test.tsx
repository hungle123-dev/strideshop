import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as session from '@/shared/lib/session';
import { renderWithQueryClient } from '@tests/render';
import { adminCatalogKeys } from '../api/admin-catalog.client';
import { NewProduct } from '../components/admin/new-product';
import { AdminProductPage } from '../components/admin/product-page';
import type { AdminProduct } from '../lib/types';

const push = vi.fn();
vi.mock('next/navigation', () => ({ useRouter: () => ({ push }) }));

const vnd = (amount: number) => ({ amount, currency: 'VND' });
const product = (over: Partial<AdminProduct> = {}): AdminProduct => ({
  id: 'p1',
  version: 5,
  name: 'Evo Runner',
  slug: 'evo-runner',
  line: 'PERFORMANCE',
  gender: 'MEN',
  categoryId: 'c1',
  description: null as unknown as string,
  attributes: { sport: 'running' },
  promotionExcluded: false,
  status: 'DRAFT',
  releasedAt: null as unknown as string,
  colorways: [
    {
      id: 'cw1',
      code: 'EVO1',
      colorName: 'Đen',
      colorFamilies: ['black', 'teal'],
      listPrice: vnd(1_500_000),
      salePrice: null as unknown as ReturnType<typeof vnd>,
      badges: ['NEW', 'TRENDING'],
      hidden: false,
      images: ['/media/products/a.png', '/media/products/b.png'],
      skus: [{ id: 'sku1', code: 'EVO1-42', sizeLabel: '42', sizeOrder: 420, hidden: false }],
    },
  ],
  ...over,
});

type Answer = { status?: number; data?: unknown; problem?: object } | 'network';
type Handler = (body: never) => Answer | Promise<Answer>;

/**
 * Backend giả: giữ một sản phẩm, lệnh sửa nào gửi `version` cũ thì 409 như thật, còn lại tăng `version`.
 * `over` thay câu trả lời của một request.
 */
function backend(over: Record<string, Handler> = {}) {
  const state = { product: product(), stock: { onHand: 10, reserved: 3, available: 7 } };
  const calls: { key: string; body: never; headers: Headers }[] = [];
  const reads: Record<string, () => unknown> = {
    'GET /api/v1/admin/categories': () => [{ id: 'c1', parentId: null, name: 'Men' }],
    'GET /api/v1/admin/products/p1': () => state.product,
    'GET /api/v1/admin/products/p1/last-edit': () => ({
      email: 'lan@example.com',
      at: '2026-12-16T03:00:00Z',
    }),
    'GET /api/v1/admin/products/p1/stock': () => [{ skuId: 'sku1', ...state.stock }],
  };
  const edit = (body: { version: number }): Answer => {
    if (body.version !== state.product.version) {
      return { status: 409, problem: { code: 'CONCURRENT_MODIFICATION' } };
    }
    state.product = { ...state.product, version: state.product.version + 1 };
    return { data: state.product };
  };
  const fetch = vi.fn(async (url: string, init: RequestInit = {}) => {
    const key = `${init.method ?? 'GET'} ${url}`;
    const body = (typeof init.body === 'string' ? JSON.parse(init.body) : undefined) as never;
    calls.push({ key, body, headers: new Headers(init.headers) });
    const answer: Answer = over[key]
      ? await over[key](body)
      : reads[key]
        ? { data: reads[key]() }
        : url.endsWith('/refresh-shop')
          ? { status: 204 }
          : edit(body);
    if (answer === 'network') throw new TypeError('Failed to fetch');
    const { status = 200, data, problem } = answer;
    if (status === 204) return new Response(null, { status });
    return Response.json(problem ?? { data }, { status });
  });
  vi.stubGlobal('fetch', fetch);
  return { state, edit, sent: (key: string) => calls.filter((call) => call.key === key) };
}

const PUT_PRODUCT = 'PUT /api/v1/admin/products/p1';
const PUT_COLORWAY = 'PUT /api/v1/admin/colorways/cw1';
const PUT_IMAGES = 'PUT /api/v1/admin/colorways/cw1/images';
const REFRESH = 'POST /admin/products/p1/refresh-shop';
const ADJUST = 'POST /api/v1/admin/skus/sku1/stock-adjustments';

const open = async () => {
  const view = renderWithQueryClient(<AdminProductPage productId="p1" />);
  await screen.findByRole('heading', { name: 'Evo Runner' });
  return view;
};
const button = (name: string | RegExp) => screen.getByRole('button', { name });
const nameBox = () => screen.getByLabelText('Tên sản phẩm');
const rename = async (name: string) => {
  await userEvent.clear(nameBox());
  await userEvent.type(nameBox(), name);
  await userEvent.click(screen.getByRole('button', { name: 'Lưu thông tin chung' }));
};

beforeEach(() => {
  push.mockClear();
  vi.spyOn(session, 'currentToken').mockResolvedValue(null);
  vi.spyOn(session, 'subscribeSession').mockReturnValue(() => {});
  const me: session.SessionState = {
    status: 'signed-in',
    account: { id: 'a1', email: 'me@example.com', role: 'ADMIN' },
  };
  vi.spyOn(session, 'sessionState').mockReturnValue(me);
});
afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('Sửa sản phẩm không đè lên người khác (WEB-15)', () => {
  it('gửi version đang xem; lưu tiếp thì dùng version vừa nhận', async () => {
    const { sent } = backend();
    await open();
    await rename('Evo Runner 2');
    expect(await screen.findByText('Đã lưu.')).toBeInTheDocument();
    await userEvent.click(button('Đưa ra bán'));
    await waitFor(() =>
      expect(sent('POST /api/v1/admin/products/p1/publish')[0].body).toEqual({ version: 6 }),
    );
    expect(sent(PUT_PRODUCT)[0].body).toMatchObject({
      version: 5,
      name: 'Evo Runner 2',
      attributes: { sport: 'running' },
    });
  });

  it('409: nói ai vừa sửa lúc nào, giữ chữ đang gõ, khóa lưu tới khi tải lại', async () => {
    const { state } = backend();
    await open();
    state.product = product({ version: 6, name: 'Tên của Lan' });
    await rename('Tên của tôi');

    expect(
      await screen.findByText('lan@example.com vừa sửa sản phẩm này lúc 16/12/2026 10:00.'),
    ).toBeInTheDocument();
    expect(nameBox()).toHaveValue('Tên của tôi');
    screen.getAllByRole('button', { name: /^Lưu/ }).forEach((b) => expect(b).toBeDisabled());

    await userEvent.click(button('Tải lại bản mới'));
    await waitFor(() => expect(nameBox()).toHaveValue('Tên của Lan'));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('trang tải lại ngầm thấy bản mới: báo ngay, không lặng lẽ lấy version mới', async () => {
    const { state } = backend();
    const { client } = await open();
    state.product = product({ version: 6, name: 'Tên của Lan' });
    await act(() => client.invalidateQueries({ queryKey: adminCatalogKeys.product('p1') }));
    expect(await screen.findByText(/lan@example.com vừa sửa/)).toBeInTheDocument();
    expect(nameBox()).toHaveValue('Evo Runner');
    expect(screen.getByRole('button', { name: 'Lưu thông tin chung' })).toBeDisabled();
  });

  it('người vừa sửa là chính mình (tab khác) thì nói vậy', async () => {
    const { state } = backend({
      'GET /api/v1/admin/products/p1/last-edit': () => ({
        data: { email: 'me@example.com', at: '2026-12-16T03:00:00Z' },
      }),
    });
    await open();
    state.product = product({ version: 6 });
    await rename('x');
    expect(await screen.findByText(/Chính bạn vừa sửa/)).toBeInTheDocument();
  });

  it('đã lưu mà mất câu trả lời: hỏi lại server và báo trang đang cũ', async () => {
    const api = backend({
      [PUT_PRODUCT]: (body) => {
        api.edit(body);
        return 'network';
      },
    });
    await open();
    await rename('Evo Runner 2');
    expect(await screen.findByText(/vừa sửa sản phẩm này/)).toBeInTheDocument();
    expect(api.sent(PUT_PRODUCT)).toHaveLength(1);
  });

  it('lỗi nghiệp vụ hiện bằng tiếng Việt, vẫn lưu lại được', async () => {
    backend({
      'POST /api/v1/admin/products/p1/publish': () => ({
        status: 409,
        problem: { code: 'PRODUCT_NOT_PUBLISHABLE' },
      }),
    });
    await open();
    await userEvent.click(button('Đưa ra bán'));
    expect(await screen.findByText(/Chưa bán được/)).toBeInTheDocument();
    expect(button('Đưa ra bán')).toBeEnabled();
  });
});

describe('Việc còn lại trước khi bán', () => {
  it('màu thiếu ảnh: nút bán khóa, chỉ ra đúng mục còn thiếu', async () => {
    const api = backend();
    const [colorway] = api.state.product.colorways;
    api.state.product = product({ colorways: [{ ...colorway, images: [] }] });
    await open();
    expect(button('Đưa ra bán')).toBeDisabled();
    expect(screen.getByText('Mỗi màu đang hiện đều có ảnh').parentElement).toHaveTextContent(
      'Chưa xong:',
    );
    expect(screen.getByText('Mỗi màu đang hiện đều có size').parentElement).toHaveTextContent(
      'Xong:',
    );
  });

  it('chưa có màu nào: form thêm màu mở sẵn', async () => {
    const api = backend();
    api.state.product = product({ colorways: [] });
    await open();
    expect(screen.getByRole('form', { name: 'Màu mới' })).toBeInTheDocument();
    expect(button('Đưa ra bán')).toBeDisabled();
  });
});

describe('Làm mới cửa hàng (WEB-15)', () => {
  it('sản phẩm đang bán: lưu xong thì báo server Next; bản nháp thì không cần', async () => {
    const api = backend();
    await open();
    await rename('Nháp');
    await screen.findByText('Đã lưu.');
    expect(api.sent(REFRESH)).toHaveLength(0);

    api.state.product = { ...api.state.product, status: 'PUBLISHED' };
    await rename('Đang bán');
    await waitFor(() => expect(api.sent(REFRESH)).toHaveLength(1));
  });

  it('báo không được thì nói khách có thể còn thấy bản cũ', async () => {
    const api = backend({ [REFRESH]: () => ({ status: 502, problem: {} }) });
    api.state.product = product({ status: 'PUBLISHED' });
    await open();
    await rename('Evo 3');
    expect(await screen.findByText(/bản cũ tối đa 10 phút/)).toBeInTheDocument();
  });
});

describe('Phối màu, ảnh, size (WEB-15)', () => {
  it('ẩn màu gửi thông tin đã lưu, không gửi chữ đang gõ dở; NEW không gửi lại', async () => {
    const { sent } = backend();
    await open();
    await userEvent.type(screen.getByLabelText('Tên màu'), ' đang gõ');
    await userEvent.click(button('Ẩn màu này'));
    await waitFor(() => expect(sent(PUT_COLORWAY)).toHaveLength(1));
    expect(sent(PUT_COLORWAY)[0].body).toEqual({
      version: 5,
      hidden: true,
      colorName: 'Đen',
      colorFamilies: ['black', 'teal'],
      listPrice: vnd(1_500_000),
      salePrice: null,
      badges: ['TRENDING'],
    });
    expect(screen.getByLabelText('Tên màu')).toHaveValue('Đen đang gõ');
  });

  it('nhóm màu lạ đang có không bị mất khi lưu lại', async () => {
    const { sent } = backend();
    await open();
    expect(screen.getByRole('checkbox', { name: 'teal' })).toBeChecked();
    await userEvent.click(screen.getByRole('button', { name: 'Lưu màu này' }));
    await waitFor(() =>
      expect(sent(PUT_COLORWAY)[0].body).toMatchObject({
        hidden: false,
        colorFamilies: expect.arrayContaining(['black', 'teal']),
      }),
    );
  });

  it('đổi thứ tự ảnh bằng nút và bằng kéo thả đều gửi cả danh sách', async () => {
    const { sent } = backend();
    await open();
    const swapped = ['/media/products/b.png', '/media/products/a.png'];
    await userEvent.click(button('Chuyển ảnh 1 ra sau'));
    await waitFor(() => expect(sent(PUT_IMAGES)[0]?.body).toEqual({ version: 5, images: swapped }));
    await waitFor(() => expect(button('Gỡ ảnh 1')).toBeEnabled());

    const [first, second] = within(screen.getByRole('article')).getAllByRole('listitem');
    fireEvent.dragStart(first, { dataTransfer: {} });
    fireEvent.drop(second);
    await waitFor(() => expect(sent(PUT_IMAGES)[1]?.body).toEqual({ version: 6, images: swapped }));
  });

  const choose = (file: File) => userEvent.upload(screen.getByLabelText('Tải ảnh lên EVO1'), file);
  const png = new File(['x'], 'a.png', { type: 'image/png' });
  const presigned = {
    'POST /api/v1/admin/media/presigned-upload': () => ({
      data: {
        uploadUrl: 'http://storage/put',
        contentType: 'image/png',
        imageUrl: '/media/products/new.png',
      },
    }),
  };

  it('tải ảnh thẳng lên kho không kèm access token, rồi mới gắn vào màu', async () => {
    vi.spyOn(session, 'currentToken').mockResolvedValue('secret');
    const { sent } = backend({
      ...presigned,
      'PUT http://storage/put': () => ({ status: 204 }),
    });
    await open();
    await choose(png);
    await waitFor(() => expect(sent(PUT_IMAGES)).toHaveLength(1));
    expect(sent(PUT_IMAGES)[0].body).toEqual({
      version: 5,
      images: ['/media/products/a.png', '/media/products/b.png', '/media/products/new.png'],
    });
    const [{ headers }] = sent('PUT http://storage/put');
    expect(headers.get('Content-Type')).toBe('image/png');
    expect(headers.get('Authorization')).toBeNull();
    expect(sent(PUT_IMAGES)[0].headers.get('Authorization')).toBe('Bearer secret');
  });

  it('kho ảnh hỏng thì không gắn gì', async () => {
    const { sent } = backend({ ...presigned, 'PUT http://storage/put': () => 'network' });
    await open();
    await choose(png);
    expect(await screen.findByText(/Chưa tải được ảnh lên kho ảnh/)).toBeInTheDocument();
    expect(sent(PUT_IMAGES)).toHaveLength(0);
  });

  it('thêm size tự điền thứ tự', async () => {
    const { sent } = backend();
    await open();
    await userEvent.type(screen.getByLabelText('Size khác'), '40 2/3');
    expect(screen.queryByLabelText('Thứ tự')).not.toBeInTheDocument();
    await userEvent.click(button('Thêm size'));
    await waitFor(() =>
      expect(sent('POST /api/v1/admin/colorways/cw1/skus')[0]?.body).toEqual({
        version: 5,
        sizeLabel: '40 2/3',
        sizeOrder: 407,
      }),
    );
  });

  it('bấm size hay dùng là thêm ngay; size đã có và size chữ thì không gợi ý cho giày', async () => {
    const { sent } = backend();
    await open();
    expect(screen.queryByRole('button', { name: 'Thêm size 42' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Thêm size XL' })).not.toBeInTheDocument();
    await userEvent.click(button('Thêm size 43'));
    await waitFor(() =>
      expect(sent('POST /api/v1/admin/colorways/cw1/skus')[0]?.body).toEqual({
        version: 5,
        sizeLabel: '43',
        sizeOrder: 430,
      }),
    );
  });

  it('size lạ thì hỏi thứ tự, chưa nhập thì không gửi', async () => {
    const { sent } = backend();
    await open();
    await userEvent.type(screen.getByLabelText('Size khác'), 'Free');
    await userEvent.click(button('Thêm size'));
    expect(await screen.findByText('Nhập số nguyên.')).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Thứ tự'), '5');
    await userEvent.click(button('Thêm size'));
    await waitFor(() =>
      expect(sent('POST /api/v1/admin/colorways/cw1/skus')[0]?.body).toMatchObject({
        sizeLabel: 'Free',
        sizeOrder: 5,
      }),
    );
  });

  it('thêm màu mới: mã thành chữ hoa, gửi kèm version', async () => {
    const { sent } = backend();
    await open();
    await userEvent.click(button('Thêm màu'));
    const form = within(screen.getByRole('form', { name: 'Màu mới' }));
    await userEvent.type(form.getByLabelText('Mã sản phẩm'), 'evo2');
    await userEvent.type(form.getByLabelText('Tên màu'), 'Trắng');
    await userEvent.click(form.getByRole('checkbox', { name: 'Trắng' }));
    await userEvent.type(form.getByLabelText('Giá bán (₫)'), '2000000');
    await userEvent.click(form.getByRole('button', { name: 'Thêm màu' }));
    await waitFor(() =>
      expect(sent('POST /api/v1/admin/products/p1/colorways')[0]?.body).toEqual({
        version: 5,
        code: 'EVO2',
        colorName: 'Trắng',
        colorFamilies: ['white'],
        listPrice: vnd(2_000_000),
        badges: [],
      }),
    );
    await waitFor(() => expect(screen.queryByRole('form', { name: 'Màu mới' })).toBeNull());
  });
});

describe('Chỉnh kho (WEB-15)', () => {
  const start = async (delta: string, reason?: string) => {
    await open();
    await userEvent.click(button('Nhập / sửa kho size 42'));
    if (reason) await userEvent.click(screen.getByRole('radio', { name: reason }));
    await userEvent.type(screen.getByLabelText('Số lượng'), delta);
    await userEvent.type(screen.getByLabelText('Ghi chú'), 'kiểm kho');
    await userEvent.click(button('Cập nhật kho'));
  };
  const keys = (calls: { headers: Headers }[]) =>
    calls.map(({ headers }) => headers.get('Idempotency-Key'));

  it('mất câu trả lời rồi bấm lại: cùng key, nên kho không cộng hai lần', async () => {
    let tries = 0;
    const { sent } = backend({
      [ADJUST]: () =>
        ++tries === 1
          ? 'network'
          : { data: { skuId: 'sku1', onHand: 60, reserved: 3, available: 57 } },
    });
    await start('50');
    expect(await screen.findByText(/không bị cộng hai lần/)).toBeInTheDocument();
    await userEvent.click(button('Cập nhật kho'));
    expect(await screen.findByRole('cell', { name: '57' })).toBeInTheDocument();
    const [first, second] = keys(sent(ADJUST));
    expect(first).toBeTruthy();
    expect(second).toBe(first);
    expect(sent(ADJUST)[0].body).toEqual({ reason: 'RECEIVE', delta: 50, note: 'kiểm kho' });
  });

  it('sửa số rồi bấm lại là lần chỉnh khác: key mới', async () => {
    const { sent } = backend({ [ADJUST]: () => 'network' });
    await start('50');
    await screen.findByText(/không bị cộng hai lần/);
    await userEvent.type(screen.getByLabelText('Số lượng'), '0');
    await userEvent.click(button('Cập nhật kho'));
    await waitFor(() => expect(sent(ADJUST)).toHaveLength(2));
    const [first, second] = keys(sent(ADJUST));
    expect(second).not.toBe(first);
  });

  it('bớt quá số bán được: nói bớt được tối đa bao nhiêu', async () => {
    backend({
      [ADJUST]: () => ({
        status: 409,
        problem: { code: 'INSUFFICIENT_STOCK', shortages: [{ available: 7 }] },
      }),
    });
    await start('-8', 'Sửa số bị lệch');
    expect(screen.getByText('Trong kho: 10 → 2')).toBeInTheDocument();
    expect(await screen.findByText(/tối đa 7/)).toBeInTheDocument();
  });

  it('nhập hàng thì không nhận số âm', async () => {
    const { sent } = backend();
    await start('-5');
    expect(await screen.findByText('Nhập số nguyên từ 1 tới 100.000.')).toBeInTheDocument();
    expect(sent(ADJUST)).toHaveLength(0);
  });
});

it('tạo sản phẩm xong thì sang trang sửa (WEB-15)', async () => {
  const { sent } = backend({
    'POST /api/v1/admin/products': () => ({ status: 201, data: product({ id: 'p9' }) }),
  });
  renderWithQueryClient(<NewProduct />);
  await userEvent.type(await screen.findByLabelText('Tên sản phẩm'), 'Evo Runner');
  await userEvent.click(button('Tạo và tiếp tục'));
  expect(await screen.findByText('Vui lòng chọn danh mục.')).toBeInTheDocument();
  await userEvent.selectOptions(screen.getByLabelText('Danh mục'), 'Men');
  await userEvent.click(button('Tạo và tiếp tục'));
  await waitFor(() => expect(push).toHaveBeenCalledWith('/admin/products/p9'));
  expect(sent('POST /api/v1/admin/products')).toHaveLength(1);
});
