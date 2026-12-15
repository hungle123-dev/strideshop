import { z } from 'zod';
import { t } from '@/shared/i18n';
import { emailField } from '@/shared/lib/email-field';

/** Như `RawPassword` ở backend; backend vẫn kiểm lại, ở đây chỉ để báo lỗi sớm. */
export const PASSWORD_MIN = 8;
const PASSWORD_MAX_BYTES = 72;

/** Đếm ký tự và byte sau khi chuẩn hóa NFKC: "ế" có máy gõ thành hai mã. */
const normalized = (password: string) => password.normalize('NFKC');

const required = (name: string) => z.string().min(1, t.validation.required(name));

/** Không `trim`: khoảng trắng hai đầu là một phần mật khẩu khách chọn. */
const newPassword = required(t.account.required.password)
  .refine((p) => [...normalized(p)].length >= PASSWORD_MIN, {
    message: t.account.passwordTooShort(PASSWORD_MIN),
  })
  .refine((p) => new TextEncoder().encode(normalized(p)).length <= PASSWORD_MAX_BYTES, {
    message: t.account.passwordTooLong,
  });

const confirmPassword = required(t.account.required.confirmPassword);

/** Hai ô mật khẩu phải khớp, so sau khi chuẩn hóa như backend. */
const sameTwice = {
  path: ['confirmPassword'],
  message: t.account.passwordMismatch,
  // Mặc định Zod chờ mọi ô khác đúng rồi mới so: email còn sai thì khách chưa thấy lỗi này.
  when: () => true,
};
const matches = (form: { password: string; confirmPassword: string }) =>
  normalized(form.password) === normalized(form.confirmPassword);

export const registerSchema = z
  .object({ email: emailField, password: newPassword, confirmPassword })
  .refine(matches, sameTwice);

/** Quên mật khẩu (AUTH-03): chỉ cần email. */
export const forgotPasswordSchema = z.object({ email: emailField });

/** Mật khẩu mới theo đúng luật đăng ký. */
export const resetPasswordSchema = z
  .object({ password: newPassword, confirmPassword })
  .refine(matches, sameTwice);

export type ResetPasswordValues = z.infer<typeof resetPasswordSchema>;

/** Đăng nhập chỉ cần có nhập: mật khẩu ngắn cũng chỉ là mật khẩu sai. */
export const loginSchema = z.object({
  email: emailField,
  password: required(t.account.required.password),
});

export type Credentials = z.infer<typeof loginSchema>;

/** Giá trị của form; `confirmPassword` chỉ có ở form đăng ký và không bao giờ gửi lên server. */
export type AuthValues = Credentials & { confirmPassword?: string };
