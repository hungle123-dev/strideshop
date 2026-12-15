package com.strideshop.identity.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.PasswordResetRepositoryPort;
import com.strideshop.identity.application.port.driven.SessionRepositoryPort;
import com.strideshop.identity.domain.exception.ResetTokenInvalidException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.PasswordReset;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Phần ghi của đặt lại mật khẩu, trong <b>một</b> transaction (AUTH-03). <b>Phần cốt lõi.</b>
 *
 * <p>Ba việc cùng thành hoặc cùng không: đánh dấu link đã dùng, đổi mật khẩu, hủy mọi phiên. Thiếu
 * một trong ba là có lỗ: link dùng lại được, hoặc mật khẩu đổi rồi mà kẻ đã vào tài khoản vẫn ở
 * lại.
 *
 * <p><b>Khóa theo thứ tự link → tài khoản → phiên.</b> Hai request cùng một link thì request sau
 * chờ ở dòng link, rồi thấy nó đã dùng. Đổi token đang chạy thì khóa phiên trước, việc hủy phiên
 * chờ nó xong; đổi token tới sau thì thấy phiên đã bị hủy. Không luồng nào khóa theo thứ tự ngược
 * lại, nên không có deadlock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetLifecycle {

    private final PasswordResetRepositoryPort resets;
    private final AccountRepositoryPort accounts;
    private final SessionRepositoryPort sessions;
    private final Clock clock;

    /**
     * @param newPasswordHash đã băm xong, trước khi mở transaction
     * @throws ResetTokenInvalidException link đã bị dùng, hết hạn hoặc bị thay trong lúc băm
     */
    @Transactional
    public void complete(String tokenHash, String newPasswordHash) {
        PasswordReset reset =
                resets.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow(ResetTokenInvalidException::new);
        Instant now = Instant.now(clock);
        reset.redeem(now);
        resets.save(reset);

        // Không thể thiếu: xóa tài khoản thì link cũng bị xóa theo (ON DELETE CASCADE).
        Account account = accounts.findById(reset.getAccountId()).orElseThrow();
        account.changePassword(newPasswordHash);
        accounts.save(account);

        int ended = sessions.revokeAll(account.getId(), now);
        log.info("password.reset account={} sessionsEnded={}", account.getId(), ended);
    }
}
