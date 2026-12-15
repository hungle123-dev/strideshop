package com.strideshop.identity.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.identity.domain.exception.ResetTokenInvalidException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Link đặt lại mật khẩu đang chờ của một tài khoản (FR-ACC-04). <b>Phần cốt lõi.</b>
 *
 * <ul>
 *   <li>Mỗi tài khoản một link: xin lần nữa thì link mới thay link cũ, email cũ hết tác dụng.
 *   <li>Giữ bản băm của token, như refresh token: đọc được DB cũng không đổi được mật khẩu.
 *   <li>Dùng được một lần, trong {@link #LIFETIME}. {@link #redeem} là toàn bộ luật đó.
 * </ul>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PasswordReset {

    /** Đủ để mở email và gõ mật khẩu mới; email lọt vào tay người khác thì cũng nhanh vô dụng. */
    public static final Duration LIFETIME = Duration.ofMinutes(30);

    private UUID accountId;
    private String tokenHash;
    private Instant expiresAt;

    /** {@code null}: chưa dùng. */
    private Instant usedAt;

    @Builder
    private static PasswordReset rehydrate(
            UUID accountId, String tokenHash, Instant expiresAt, Instant usedAt) {
        PasswordReset reset = new PasswordReset();
        reset.accountId = accountId;
        reset.tokenHash = tokenHash;
        reset.expiresAt = expiresAt;
        reset.usedAt = usedAt;
        return reset;
    }

    /** Bên gọi sinh token ngẫu nhiên, gửi bản gốc qua email và chỉ đưa bản băm vào đây. */
    public static PasswordReset issue(UUID accountId, String tokenHash, Instant now) {
        Preconditions.requireNonNull(accountId, "accountId");
        Preconditions.requireNotBlank(tokenHash, "tokenHash");
        return PasswordReset.builder()
                .accountId(accountId)
                .tokenHash(tokenHash)
                .expiresAt(now.plus(LIFETIME))
                .build();
    }

    /**
     * Chưa dùng và chưa hết hạn. Chỉ để xem trước, không giữ chỗ: hai người cùng thấy {@code true}.
     */
    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /**
     * Dùng link. Gọi khi đang khóa dòng: hai request cùng một link thì request sau thấy {@code
     * usedAt} của request trước và bị từ chối.
     *
     * @throws ResetTokenInvalidException đã dùng hoặc đã hết hạn; một lỗi chung cho cả hai lý do
     */
    public void redeem(Instant now) {
        if (!isUsable(now)) {
            throw new ResetTokenInvalidException();
        }
        usedAt = now;
    }
}
