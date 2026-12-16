package com.strideshop.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * A real S3 API for integration tests (ADM-02): whether a presigned URL is accepted is decided by
 * the storage, so a mock would prove nothing. Same image, flags and keys as docker-compose.yml.
 */
@TestConfiguration(proxyBeanMethods = false)
public class SeaweedFsTestcontainer {

    public static final String IMAGE = "chrislusf/seaweedfs:4.58";
    public static final String BUCKET = "strideshop-images";
    public static final String WEB_ORIGIN = "http://localhost:3000";

    private static final int S3_PORT = 8333;

    @Bean
    GenericContainer<?> seaweedfs() {
        return new GenericContainer<>(IMAGE)
                .withExposedPorts(S3_PORT)
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../infra/docker/seaweedfs/s3.json"),
                        "/etc/seaweedfs/s3.json")
                .withCommand(
                        "mini",
                        "-dir=/data",
                        "-bucket=" + BUCKET,
                        "-s3.config=/etc/seaweedfs/s3.json",
                        "-s3.allowedOrigins=" + WEB_ORIGIN,
                        "-webdav=false",
                        "-admin.ui=false")
                .waitingFor(Wait.forLogMessage(".*created bucket " + BUCKET + ".*", 1));
    }

    @Bean
    DynamicPropertyRegistrar imageStorageProperties(GenericContainer<?> seaweedfs) {
        return registry -> {
            String prefix = "strideshop.catalog.images.";
            registry.add(prefix + "endpoint", () -> endpoint(seaweedfs));
            registry.add(prefix + "bucket", () -> BUCKET);
            registry.add(prefix + "access-key-id", () -> "strideshop-dev");
            registry.add(prefix + "secret-access-key", () -> "strideshop-dev-secret");
        };
    }

    private static String endpoint(GenericContainer<?> seaweedfs) {
        return "http://" + seaweedfs.getHost() + ":" + seaweedfs.getMappedPort(S3_PORT);
    }
}
