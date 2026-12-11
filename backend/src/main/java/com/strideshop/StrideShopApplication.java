package com.strideshop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the modular monolith (docs/04-architecture.md §4). Each top-level package below
 * {@code com.strideshop} is a module; component scanning starts here so every module is picked up.
 */
@SpringBootApplication
public class StrideShopApplication {

    public static void main(String[] args) {
        SpringApplication.run(StrideShopApplication.class, args);
    }
}
