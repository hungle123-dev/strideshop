package com.strideshop.devseed.infrastructure.runner;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.strideshop.devseed.application.port.driving.SeedDevDataUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Chạy seed lúc khởi động, chỉ khi bật profile {@code seed}:
 *
 * <pre>./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed</pre>
 */
@Component
@Profile("seed")
@RequiredArgsConstructor
public class DevSeedRunner implements ApplicationRunner {

    private final SeedDevDataUseCase seeder;

    @Value("${strideshop.seed.products:1500}")
    private int productCount;

    @Value("${strideshop.seed.random-seed:42}")
    private long randomSeed;

    @Override
    public void run(ApplicationArguments args) {
        seeder.seed(productCount, randomSeed);
    }
}
