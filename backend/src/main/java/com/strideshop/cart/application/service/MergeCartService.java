package com.strideshop.cart.application.service;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;

import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.dto.MergedCartView;
import com.strideshop.cart.application.port.driving.MergeCartUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Gộp giỏ khi đăng nhập (CART-05). Hai request đua nhau (gửi lại vì mạng chậm, hai máy cùng đăng
 * nhập lần đầu, tab khác đang thêm hàng) thì một bên thua và <b>cả transaction</b> của nó bị hủy:
 * chưa cộng gì. Thử lại là đọc lại từ đầu và thấy kết quả của bên thắng, nên thử lại luôn an toàn,
 * khách không cần biết.
 *
 * <p>Không có {@code @Transactional}, có chủ đích: mỗi lần thử phải là một transaction mới.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MergeCartService implements MergeCartUseCase {

    static final int MAX_ATTEMPTS = 5;

    private final CartMerger merger;

    @Override
    public MergedCartView merge(MergeCartCommand command) {
        for (int attempt = 1; ; attempt++) {
            try {
                return merger.merge(command);
            } catch (ConcurrencyFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
                log.info("cart.merge.retry attempt={}", attempt);
            }
        }
    }
}
