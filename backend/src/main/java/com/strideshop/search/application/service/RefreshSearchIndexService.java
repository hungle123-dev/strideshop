package com.strideshop.search.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.search.application.port.driven.SearchIndexWritePort;
import com.strideshop.search.application.port.driving.RefreshSearchIndexUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Một transaction: người đang tìm thấy chỉ mục cũ cho tới lúc commit, rồi thấy cả bản mới, không
 * thấy nửa vời.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshSearchIndexService implements RefreshSearchIndexUseCase {

    private final SearchIndexWritePort index;

    @Override
    @Transactional
    public int refresh() {
        long start = System.nanoTime();
        int changed = index.rebuild();
        if (changed > 0) {
            log.info(
                    "search.index.refreshed changed={} in {} ms",
                    changed,
                    (System.nanoTime() - start) / 1_000_000);
        }
        return changed;
    }
}
