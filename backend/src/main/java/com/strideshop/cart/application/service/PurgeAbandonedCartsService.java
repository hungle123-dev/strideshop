package com.strideshop.cart.application.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.cart.application.port.driven.AbandonedCartPort;
import com.strideshop.cart.application.port.driven.AbandonedCartPort.Candidate;
import com.strideshop.cart.application.port.driven.MergedCartsPort;
import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dọn giỏ vãng lai (CART-06). Giỏ của tài khoản không bao giờ bị xóa: khách đăng nhập lại là thấy.
 *
 * <p>Không có transaction bao cả lần chạy: mỗi lô một câu {@code DELETE}, tự commit, nên không giữ
 * khóa lâu và một lô lỗi không làm mất các lô đã xóa. Lô sau đọc tiếp từ con trỏ (giỏ cuối của lô
 * trước), không đọc lại từ đầu: lô lỗi không chặn phần còn lại (loại 4 ở {@code docs/reviews}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurgeAbandonedCartsService implements PurgeAbandonedCartsUseCase {

    /** Giỏ vãng lai không đổi gì chừng này thì coi như bỏ (DISC-01). */
    static final Duration RETENTION = Duration.ofDays(30);

    private final AbandonedCartPort carts;
    private final MergedCartsPort mergedCarts;

    @Override
    public PurgeRun purge(Instant now, int batchSize, int maxBatches) {
        Instant before = now.minus(RETENTION);
        Candidate cursor = null;
        int deleted = 0;
        int failedBatches = 0;
        for (int batch = 0; batch < maxBatches; batch++) {
            List<Candidate> candidates =
                    carts.findGuestCartsNotChangedSince(before, cursor, batchSize);
            if (candidates.isEmpty()) {
                break;
            }
            cursor = candidates.getLast();
            List<UUID> ids = candidates.stream().map(Candidate::id).toList();
            try {
                deleted += carts.deleteGuestCartsNotChangedSince(ids, before);
            } catch (RuntimeException e) {
                // con trỏ đã qua lô này: lô sau vẫn chạy, lần chạy sau đọc lại lô này từ đầu
                failedBatches++;
                log.warn("cart.cleanup.batch.failed carts={}", ids.size(), e);
            }
            if (candidates.size() < batchSize) {
                break;
            }
        }
        // Dấu vết gộp giỏ (REV-08) chỉ cần tới khi đơn chưa trả của giỏ cũ kết thúc: cùng hạn.
        int merges = mergedCarts.purge(before);
        if (merges > 0) {
            log.info("cart.cleanup.merges deleted={}", merges);
        }
        PurgeRun run = new PurgeRun(deleted, failedBatches);
        if (deleted + failedBatches > 0) {
            log.info("cart.cleanup.run before={} result={}", before, run);
        }
        return run;
    }
}
