package com.strideshop.devseed.infrastructure.runner;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.strideshop.devseed.application.port.driving.SeedDevDataUseCase;

class DevSeedRunnerTest {

    @Test
    void run_seedsWithConfiguredCountAndRandomSeed() {
        SeedDevDataUseCase seeder = mock(SeedDevDataUseCase.class);
        DevSeedRunner runner = new DevSeedRunner(seeder);
        ReflectionTestUtils.setField(runner, "productCount", 1500);
        ReflectionTestUtils.setField(runner, "randomSeed", 42L);

        runner.run(null);

        verify(seeder).seed(1500, 42L);
    }
}
