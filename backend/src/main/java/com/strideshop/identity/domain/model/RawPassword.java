package com.strideshop.identity.domain.model;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Mật khẩu người dùng vừa gõ, chưa băm (FR-ACC-01). Chỉ sống trong một request: không lưu, không
 * ghi log ({@link #toString()} che hoàn toàn).
 *
 * <ul>
 *   <li>Ít nhất {@value #MIN_LENGTH} ký tự. Không bắt phải có chữ hoa, số, ký tự đặc biệt: luật đó
 *       chỉ đẩy người dùng tới "Matkhau1!". Chặn mật khẩu phổ biến hiệu quả hơn.
 *   <li>Nhiều nhất {@value #MAX_BYTES} byte UTF-8: BCrypt bỏ qua phần sau đó, hai mật khẩu dài khác
 *       nhau ở đuôi sẽ thành một. Từ chối thẳng thay vì âm thầm cắt.
 *   <li>Chuẩn hóa NFKC: "ế" gõ ở máy này có thể là một ký tự, ở máy khác là hai (ê + dấu sắc).
 *       Không chuẩn hóa thì cùng một mật khẩu tiếng Việt mà đổi máy là đăng nhập sai.
 *   <li>Không cắt khoảng trắng hai đầu: đó là lựa chọn của người dùng.
 * </ul>
 */
public record RawPassword(String value) {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_BYTES = 72;

    public RawPassword {
        Preconditions.requireNonNull(value, "password");
        value = Normalizer.normalize(value, Normalizer.Form.NFKC);
        if (value.codePointCount(0, value.length()) < MIN_LENGTH) {
            throw new IllegalArgumentException(
                    "password must have at least " + MIN_LENGTH + " characters");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("password must be at most " + MAX_BYTES + " bytes");
        }
    }

    @Override
    public String toString() {
        return "RawPassword[***]";
    }
}
