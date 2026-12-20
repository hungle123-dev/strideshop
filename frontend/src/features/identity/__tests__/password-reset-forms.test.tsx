import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/shared/lib/api-client';
import { reloadAt } from '@/shared/lib/browser';
import { renderWithQueryClient } from '@tests/render';
import { identityApi } from '../api/identity.client';
import { ForgotPasswordForm, ResetPasswordForm } from '../components/password-reset-forms';

vi.mock('../api/identity.client', () => ({
  identityApi: { forgotPassword: vi.fn(), resetPassword: vi.fn() },
}));
vi.mock('@/shared/lib/browser', () => ({ reloadAt: vi.fn() }));

const TOKEN = 'abc_DEF-123';
const NEW_PASSWORD = 'giay chay bo moi';

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(identityApi.forgotPassword).mockResolvedValue(undefined);
  vi.mocked(identityApi.resetPassword).mockResolvedValue(undefined);
});

describe('ForgotPasswordForm', () => {
  it('gửi email rồi luôn nói "nếu có tài khoản", gửi lại được', async () => {
    renderWithQueryClient(<ForgotPasswordForm />);

    await userEvent.type(screen.getByLabelText('Email'), ' an@example.com ');
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại mật khẩu' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      /Nếu an@example.com có tài khoản.*30 phút/,
    );
    expect(identityApi.forgotPassword).toHaveBeenCalledWith('an@example.com');

    await userEvent.click(screen.getByRole('button', { name: 'Gửi lại' }));
    expect(
      screen.getByRole('button', { name: 'Gửi liên kết đặt lại mật khẩu' }),
    ).toBeInTheDocument();
  });

  it('email sai dạng thì không gọi API', async () => {
    renderWithQueryClient(<ForgotPasswordForm />);

    await userEvent.type(screen.getByLabelText('Email'), 'an@');
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại mật khẩu' }));

    expect(await screen.findByText(/Email chưa đúng/)).toBeInTheDocument();
    expect(identityApi.forgotPassword).not.toHaveBeenCalled();
  });

  it('mất mạng thì báo lỗi chung', async () => {
    vi.mocked(identityApi.forgotPassword).mockRejectedValue(new TypeError('Failed to fetch'));
    renderWithQueryClient(<ForgotPasswordForm />);

    await userEvent.type(screen.getByLabelText('Email'), 'an@example.com');
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại mật khẩu' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Chưa thực hiện được');
  });
});

describe('ResetPasswordForm', () => {
  afterEach(() => window.history.replaceState(null, '', '/'));

  function openLink(hash: string) {
    window.history.replaceState(null, '', `/reset-password${hash}`);
    renderWithQueryClient(<ResetPasswordForm />);
  }

  async function fill(password: string, again = password) {
    await userEvent.type(screen.getByLabelText('Mật khẩu mới'), password);
    await userEvent.type(screen.getByLabelText('Nhập lại mật khẩu'), again);
    await userEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }));
  }

  it('đọc token sau dấu #, xóa nó khỏi thanh địa chỉ, đổi xong thì tải lại trang đăng nhập', async () => {
    openLink(`#token=${TOKEN}`);

    expect(await screen.findByLabelText('Mật khẩu mới')).toBeInTheDocument();
    expect(window.location.hash).toBe('');
    expect(window.location.pathname).toBe('/reset-password');

    await fill(NEW_PASSWORD);

    await waitFor(() => expect(reloadAt).toHaveBeenCalledWith('/login?reset=1'));
    expect(identityApi.resetPassword).toHaveBeenCalledWith(TOKEN, NEW_PASSWORD);
  });

  it('link thiếu token thì mời xin liên kết mới', async () => {
    openLink('');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Liên kết đặt lại mật khẩu không đầy đủ',
    );
    expect(screen.getByRole('link', { name: 'Yêu cầu liên kết mới' })).toHaveAttribute(
      'href',
      '/forgot-password',
    );
  });

  it('nhập lại không khớp hay quá ngắn thì không gọi API', async () => {
    openLink(`#token=${TOKEN}`);
    await screen.findByLabelText('Mật khẩu mới');

    await fill('ngan', 'ngan');
    expect(await screen.findByText(/ít nhất 8 ký tự/)).toBeInTheDocument();

    await userEvent.clear(screen.getByLabelText('Mật khẩu mới'));
    await userEvent.clear(screen.getByLabelText('Nhập lại mật khẩu'));
    await fill(NEW_PASSWORD, `${NEW_PASSWORD}!`);
    expect(await screen.findByText('Mật khẩu nhập lại không khớp.')).toBeInTheDocument();

    expect(identityApi.resetPassword).not.toHaveBeenCalled();
  });

  it('link đã dùng hoặc hết hạn thì thay form bằng lời mời xin liên kết mới', async () => {
    vi.mocked(identityApi.resetPassword).mockRejectedValue(
      new ApiError({ status: 400, code: 'RESET_TOKEN_INVALID' }),
    );
    openLink(`#token=${TOKEN}`);
    await screen.findByLabelText('Mật khẩu mới');

    await fill(NEW_PASSWORD);

    expect(await screen.findByRole('alert')).toHaveTextContent(/đã hết hạn.*liên kết mới/);
    expect(screen.queryByLabelText('Mật khẩu mới')).not.toBeInTheDocument();
    expect(reloadAt).not.toHaveBeenCalled();
  });

  it('mật khẩu quá phổ biến thì báo ngay dưới ô mật khẩu', async () => {
    vi.mocked(identityApi.resetPassword).mockRejectedValue(
      new ApiError({ status: 400, code: 'PASSWORD_TOO_COMMON' }),
    );
    openLink(`#token=${TOKEN}`);
    await screen.findByLabelText('Mật khẩu mới');

    await fill('password123');

    expect(await screen.findByText(/quá dễ đoán/)).toBeInTheDocument();
    expect(screen.getByLabelText('Mật khẩu mới')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
