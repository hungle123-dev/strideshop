package com.strideshop.search.infrastructure.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.search.application.port.driving.RefreshSearchIndexUseCase;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Làm mới chỉ mục tìm kiếm (ADR-0017): chữ và số đếm facet trễ tối đa chừng này so với catalog và
 * tồn kho. Chạy ngay khi khởi động để bản mới deploy không phải chờ một phút mới tìm được.
 */
@Component
@RequiredArgsConstructor
public class SearchIndexJob {

    private final RefreshSearchIndexUseCase refreshSearchIndex;

    @Scheduled(
            fixedDelayString = "${strideshop.search.refresh-interval:PT1M}",
            initialDelayString = "PT5S")
    @SchedulerLock(name = "search-index", lockAtMostFor = "PT5M", lockAtLeastFor = "PT10S")
    // Integer, không phải int: instance khác đang giữ khóa thì ShedLock không chạy và trả null, nên
    // nó từ chối khóa method trả kiểu nguyên thủy (LockingNotSupportedException).
    public Integer run() {
        return refreshSearchIndex.refresh();
    }
}
