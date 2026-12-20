import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { toast } from 'sonner';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { mergeGuestShopping } from '../hooks/use-auth';
import { ApiError } from '@/shared/lib/api-client';
import * as session from '@/shared/lib/session';
import { renderWithQueryClient } from '@tests/render';
import { identityApi } from '../api/identity.client';
import { LoginForm, RegisterForm } from '../components/auth-form';

const router = { replace: vi.fn() };
let search = '';
vi.mock('next/navigation', () => ({
  useRouter: () => router,
  useSearchParams: () => new URLSearchParams(search),
}));
vi.mock('sonner', () => ({ toast: { error: vi.fn() } }));
vi.mock('../api/identity.client', () => ({ identityApi: { register: vi.fn() } }));

const account = { id: 'an', email: 'an@example.com', role: 'CUSTOMER' };
let state: session.SessionState;
const listeners = new Set<() => void>();

/** Phiên giả: `signIn` thành công thì đổi trạng thái như module thật. */
function become(next: session.SessionState) {
  state = next;
  listeners.forEach((listener) => listener());
}

beforeEach(() => {
  vi.clearAllMocks();
  search = '';
  state = { status: 'guest' };
  vi.spyOn(session, 'sessionState').mockImplementation(() => state);
  vi.spyOn(session, 'subscribeSession').mockImplementation((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  });
  vi.spyOn(session, 'signIn').mockImplementation(async () =>
    become({ status: 'signed-in', account }),
  );
  vi.mocked(identityApi.register).mockResolvedValue(account);
});

async function fill(email: string, password: string, button: string, again = password) {
  if (email) await userEvent.type(screen.getByLabelText('Email'), email);
  if (password) await userEvent.type(screen.getByLabelText('Mật khẩu'), password);
  const confirm = screen.queryByLabelText('Nhập lại mật khẩu');
  if (confirm && again) await userEvent.type(confirm, again);
  await userEvent.click(screen.getByRole('button', { name: button }));
}

describe('LoginForm', () => {
  it('có con mắt, không có ô nhập lại; gửi đi thì ẩn mật khẩu lại', async () => {
    vi.mocked(session.signIn).mockRejectedValue(new TypeError('Failed to fetch'));
    renderWithQueryClient(<LoginForm />);
    expect(screen.queryByLabelText('Nhập lại mật khẩu')).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Hiện mật khẩu' }));
    await fill('an@example.com', 'giay chay bo', 'Đăng nhập');

    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.getByLabelText('Mật khẩu')).toHaveAttribute('type', 'password');
  });

  it('đăng nhập xong thì về chỗ cũ', async () => {
    search = 'next=%2Fcart';
    renderWithQueryClient(<LoginForm />);

    await fill('an@example.com', 'giay chay bo', 'Đăng nhập');

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/cart'));
    expect(vi.mocked(session.signIn).mock.calls[0][0]).toEqual({
      email: 'an@example.com',
      password: 'giay chay bo',
    });
    expect(vi.mocked(session.signIn).mock.calls[0][1]).toBe(mergeGuestShopping);
  });

  it('next trỏ ra ngoài thì về trang chủ; link đăng ký cũng không mang theo', async () => {
    search = 'next=https%3A%2F%2Fevil.example';
    renderWithQueryClient(<LoginForm />);

    expect(screen.getByRole('link', { name: 'Đăng ký' })).toHaveAttribute('href', '/register');
    await fill('an@example.com', 'giay chay bo', 'Đăng nhập');
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/'));
  });

  it('đã đăng nhập (kể cả từ tab khác) thì rời trang ngay', async () => {
    renderWithQueryClient(<LoginForm />);
    expect(router.replace).not.toHaveBeenCalled();

    act(() => become({ status: 'signed-in', account }));

    expect(router.replace).toHaveBeenCalledWith('/');
  });

  it.each(['INVALID_CREDENTIALS', 'VALIDATION_FAILED'])(
    '%s: cùng một câu, không nói sai email hay sai mật khẩu',
    async (code) => {
      vi.mocked(session.signIn).mockRejectedValue(new ApiError({ status: 401, code }));
      renderWithQueryClient(<LoginForm />);

      await fill('an@example.com', 'sai', 'Đăng nhập');

      expect(await screen.findByRole('alert')).toHaveTextContent('Email hoặc mật khẩu không đúng.');
      expect(router.replace).not.toHaveBeenCalled();

      await userEvent.type(screen.getByLabelText('Mật khẩu'), 'x');
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    },
  );
});

describe('LoginForm — quên mật khẩu (AUTH-03)', () => {
  it('có link quên mật khẩu, không có thông báo khi chưa đổi', () => {
    renderWithQueryClient(<LoginForm />);

    expect(screen.getByRole('link', { name: 'Quên mật khẩu?' })).toHaveAttribute(
      'href',
      '/forgot-password',
    );
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('vừa đặt lại mật khẩu thì nói đã đổi, mời đăng nhập lại', () => {
    search = 'reset=1';
    renderWithQueryClient(<LoginForm />);

    expect(screen.getByRole('status')).toHaveTextContent(/Đã đổi mật khẩu.*đăng xuất/);
  });
});

describe('RegisterForm', () => {
  it('đăng ký xong thì đăng nhập luôn', async () => {
    renderWithQueryClient(<RegisterForm />);

    await fill('an@example.com', 'giay chay bo', 'Đăng ký');

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/'));
    expect(identityApi.register).toHaveBeenCalledBefore(vi.mocked(session.signIn));
    expect(vi.mocked(session.signIn).mock.calls[0][1]).toBe(mergeGuestShopping);
    // ô nhập lại chỉ để so ở trình duyệt
    expect(identityApi.register).toHaveBeenCalledWith({
      email: 'an@example.com',
      password: 'giay chay bo',
    });
  });

  it('nhập lại khác: báo ngay cả khi email còn sai, sửa ô đầu cho khớp thì hết lỗi', async () => {
    renderWithQueryClient(<RegisterForm />);
    const mismatch = 'Mật khẩu nhập lại không khớp.';

    await fill('an@', 'giay chay b', 'Đăng ký', 'giay chay bo');
    expect(await screen.findByText(mismatch)).toBeInTheDocument();
    expect(screen.getByText(/Email chưa đúng/)).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'o');
    await waitFor(() => expect(screen.queryByText(mismatch)).not.toBeInTheDocument());
    expect(identityApi.register).not.toHaveBeenCalled();
  });

  it('con mắt hiện và ẩn cả hai ô, không gửi form', async () => {
    renderWithQueryClient(<RegisterForm />);
    const inputs = [screen.getByLabelText('Mật khẩu'), screen.getByLabelText('Nhập lại mật khẩu')];

    const [first] = screen.getAllByRole('button', { name: 'Hiện mật khẩu' });
    await userEvent.click(first);
    inputs.forEach((input) => expect(input).toHaveAttribute('type', 'text'));
    expect(screen.queryByText(/Vui lòng nhập/)).not.toBeInTheDocument();

    const [, second] = screen.getAllByRole('button', { name: 'Ẩn mật khẩu' });
    await userEvent.click(second);
    inputs.forEach((input) => expect(input).toHaveAttribute('type', 'password'));
  });

  it('bỏ trống: mỗi ô nói rõ còn thiếu gì', async () => {
    renderWithQueryClient(<RegisterForm />);

    await fill('', '', 'Đăng ký');

    expect(await screen.findByText('Vui lòng nhập email.')).toBeInTheDocument();
    expect(screen.getByText('Vui lòng nhập mật khẩu.')).toBeInTheDocument();
    expect(screen.getByText('Vui lòng nhập lại mật khẩu.')).toBeInTheDocument();
  });

  it('báo lỗi ngay, không gọi API: email sai dạng, mật khẩu ngắn', async () => {
    renderWithQueryClient(<RegisterForm />);

    await fill('an@', 'ngan', 'Đăng ký');

    expect(await screen.findByText(/Email chưa đúng/)).toBeInTheDocument();
    expect(screen.getByText('Mật khẩu phải có ít nhất 8 ký tự.')).toBeInTheDocument();
    expect(identityApi.register).not.toHaveBeenCalled();
  });

  it('mật khẩu quá 72 byte bị từ chối dù chưa tới 72 ký tự', async () => {
    renderWithQueryClient(<RegisterForm />);
    await fill('an@example.com', 'ế'.repeat(25), 'Đăng ký');
    expect(await screen.findByText(/Mật khẩu quá dài/)).toBeInTheDocument();
  });

  it.each([
    ['EMAIL_TAKEN', 'Email', /đã có tài khoản\. Hãy đăng nhập/],
    ['PASSWORD_TOO_COMMON', 'Mật khẩu', /quá dễ đoán/],
  ])('%s: lỗi nằm ở đúng ô, gõ lại thì hết, không thử đăng nhập', async (code, label, message) => {
    vi.mocked(identityApi.register).mockRejectedValue(new ApiError({ status: 409, code }));
    renderWithQueryClient(<RegisterForm />);

    await fill('an@example.com', 'giay chay bo', 'Đăng ký');

    const input = screen.getByLabelText(label);
    await waitFor(() => expect(input).toHaveAccessibleDescription(message));
    expect(input).toBeInvalid();
    expect(input).toHaveFocus();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument(); // không báo thêm ở cuối form
    expect(session.signIn).not.toHaveBeenCalled();

    await userEvent.type(input, 'x');
    await waitFor(() => expect(input).toBeValid());
    expect(screen.queryByText(message)).not.toBeInTheDocument();
  });

  it('tạo được tài khoản mà đăng nhập lỗi: sang trang đăng nhập, không báo đăng ký hỏng', async () => {
    search = 'next=%2Fcart';
    vi.mocked(session.signIn).mockRejectedValue(new TypeError('Failed to fetch'));
    renderWithQueryClient(<RegisterForm />);

    await fill('an@example.com', 'giay chay bo', 'Đăng ký');

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/login?next=%2Fcart'));
    expect(toast.error).toHaveBeenCalledWith(expect.stringContaining('Đã tạo tài khoản'));
  });
});
