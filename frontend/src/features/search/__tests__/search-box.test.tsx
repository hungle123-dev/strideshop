import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderWithQueryClient } from '@tests/render';
import { SearchBox } from '../components/search-box';
import type { ProductSuggestion } from '../lib/types';

const push = vi.fn();
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push }),
}));

function suggestion(code: string, name: string): ProductSuggestion {
  return {
    colorwayCode: code,
    productSlug: name.toLowerCase().replace(/ /g, '-'),
    name,
    colorName: 'Core Black',
    imageUrl: null,
    price: { list: { amount: 3_000_000, currency: 'VND' }, sale: null, discountPercent: null },
  };
}

const AERO = [suggestion('AER1', 'Aero Runner'), suggestion('AER9', 'Aero Glide')];

type Answer = ProductSuggestion[] | Promise<ProductSuggestion[]>;

/** fetch giả: trả theo `q`; ghi lại `q` và `signal` của từng lần gọi. */
function stubFetch(answer: (q: string) => Answer) {
  const calls: { q: string; signal?: AbortSignal | null }[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const q = new URL(url, 'http://x').searchParams.get('q') ?? '';
      calls.push({ q, signal: init?.signal });
      return Response.json({ data: await answer(q) });
    }),
  );
  return calls;
}

function input() {
  return screen.getByRole('combobox', { name: 'Tìm sản phẩm' });
}

describe('SearchBox', () => {
  beforeEach(() => push.mockClear());
  afterEach(() => vi.unstubAllGlobals());

  it('chỉ hỏi server từ 2 ký tự, và một lần sau khi ngừng gõ', async () => {
    const calls = stubFetch(() => AERO);
    renderWithQueryClient(<SearchBox />);

    await userEvent.type(input(), 'a');
    await new Promise((resolve) => setTimeout(resolve, 400));
    expect(calls).toHaveLength(0);

    await userEvent.type(input(), 'ero');
    expect(await screen.findByRole('option', { name: /Aero Runner/ })).toBeInTheDocument();
    expect(calls.map((c) => c.q)).toEqual(['aero']);
    expect(input()).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('status')).toHaveTextContent('2 gợi ý');
  });

  it('hủy request cũ; trả lời muộn của chữ cũ không đè chữ mới', async () => {
    let answerOld: (value: ProductSuggestion[]) => void = () => {};
    const calls = stubFetch((q) =>
      q === 'ae' ? new Promise((resolve) => (answerOld = resolve)) : [AERO[0]],
    );
    renderWithQueryClient(<SearchBox />);

    await userEvent.type(input(), 'ae');
    await waitFor(() => expect(calls).toHaveLength(1));
    await userEvent.type(input(), 'ro');
    expect(await screen.findByRole('option', { name: /Aero Runner/ })).toBeInTheDocument();

    expect(calls[0].signal?.aborted).toBe(true);
    answerOld([suggestion('OLD1', 'Old Shoe')]);
    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(screen.queryByRole('option', { name: /Old Shoe/ })).not.toBeInTheDocument();
    expect(screen.getAllByRole('option')).toHaveLength(1);
  });

  it('mũi tên chọn gợi ý (đi vòng), Enter mở đúng sản phẩm', async () => {
    stubFetch(() => AERO);
    renderWithQueryClient(<SearchBox />);
    await userEvent.type(input(), 'aero');
    await screen.findAllByRole('option');

    await userEvent.keyboard('{ArrowDown}');
    const first = screen.getByRole('option', { name: /Aero Runner/ });
    expect(first).toHaveAttribute('aria-selected', 'true');
    expect(input()).toHaveAttribute('aria-activedescendant', first.id);

    await userEvent.keyboard('{ArrowDown}{ArrowDown}'); // qua cuối thì về đầu
    expect(first).toHaveAttribute('aria-selected', 'true');
    await userEvent.keyboard('{ArrowUp}'); // trên đầu thì xuống cuối
    expect(screen.getByRole('option', { name: /Aero Glide/ })).toHaveAttribute(
      'aria-selected',
      'true',
    );

    await userEvent.keyboard('{Enter}');
    expect(push).toHaveBeenCalledWith('/products/aero-glide/AER9');
    expect(input()).toHaveAttribute('aria-expanded', 'false');
  });

  it('Enter khi chưa chọn gợi ý thì tìm cả chữ', async () => {
    stubFetch(() => AERO);
    renderWithQueryClient(<SearchBox />);

    await userEvent.type(input(), '  giày chạy {Enter}');

    expect(push).toHaveBeenCalledWith('/search?q=gi%C3%A0y+ch%E1%BA%A1y');
  });

  it('bấm vào gợi ý thì mở sản phẩm', async () => {
    stubFetch(() => AERO);
    renderWithQueryClient(<SearchBox />);
    await userEvent.type(input(), 'aero');

    await userEvent.click(await screen.findByRole('option', { name: /Aero Runner/ }));

    expect(push).toHaveBeenCalledWith('/products/aero-runner/AER1');
  });

  it('Esc đóng danh sách, Esc lần nữa xóa chữ', async () => {
    stubFetch(() => AERO);
    renderWithQueryClient(<SearchBox />);
    await userEvent.type(input(), 'aero');
    await screen.findAllByRole('option');

    await userEvent.keyboard('{Escape}');
    expect(input()).toHaveAttribute('aria-expanded', 'false');
    expect(input()).toHaveValue('aero');

    await userEvent.keyboard('{Escape}');
    expect(input()).toHaveValue('');
    await userEvent.keyboard('{Escape}');
    expect(input()).not.toHaveFocus();
  });

  it('không có gợi ý thì nói rõ và mời nhấn Enter', async () => {
    stubFetch(() => []);
    renderWithQueryClient(<SearchBox />);

    await userEvent.type(input(), 'zz');

    expect(await screen.findByText(/Không có sản phẩm nào bắt đầu bằng “zz”/)).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Không có gợi ý');
    expect(input()).toHaveAttribute('aria-expanded', 'false');
  });
});
