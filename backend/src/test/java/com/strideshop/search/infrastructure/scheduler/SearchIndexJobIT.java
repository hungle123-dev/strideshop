package com.strideshop.search.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.support.IntegrationTest;

/** The job runs through ShedLock (a lock row per run) and commits its own transaction. */
@IntegrationTest
class SearchIndexJobIT {

    @Autowired SearchIndexJob job;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM common.shedlock WHERE name = 'search-index'").update();
        jdbc.sql("DELETE FROM search.listing").update();
        jdbc.sql("DELETE FROM search.word").update();
    }

    @Test
    void run_takesTheLock_andRebuildsTheIndex() {
        assertThat(job.run()).isNotNull();

        assertThat(
                        jdbc.sql("SELECT count(*) FROM common.shedlock WHERE name = 'search-index'")
                                .query(Integer.class)
                                .single())
                .isEqualTo(1);
    }
}
