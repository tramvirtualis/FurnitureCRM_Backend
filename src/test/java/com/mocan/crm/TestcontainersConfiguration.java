package com.mocan.crm;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL, Redis và MinIO thật cho test tích hợp, cùng phiên bản với docker-compose.yml.
 * Container dùng chung cho mọi test cùng context nên chỉ khởi động một lần.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	private static final String MINIO_USER = "minio-test";
	private static final String MINIO_PASSWORD = "minio-test-password";

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer() {
		return new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));
	}

	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redisContainer() {
		return new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
	}

	@Bean
	GenericContainer<?> minioContainer() {
		return new GenericContainer<>(DockerImageName.parse("cgr.dev/chainguard/minio:latest"))
				.withCommand("server", "/data")
				.withEnv("MINIO_ROOT_USER", MINIO_USER)
				.withEnv("MINIO_ROOT_PASSWORD", MINIO_PASSWORD)
				.withExposedPorts(9000)
				.waitingFor(Wait.forHttp("/minio/health/live").forPort(9000));
	}

	// MinIO chưa có @ServiceConnection nên tự khai báo địa chỉ và khóa cho app.storage
	@Bean
	DynamicPropertyRegistrar minioProperties(GenericContainer<?> minioContainer) {
		return registry -> {
			registry.add("app.storage.endpoint",
					() -> "http://" + minioContainer.getHost() + ":" + minioContainer.getMappedPort(9000));
			registry.add("app.storage.access-key", () -> MINIO_USER);
			registry.add("app.storage.secret-key", () -> MINIO_PASSWORD);
		};
	}

}
