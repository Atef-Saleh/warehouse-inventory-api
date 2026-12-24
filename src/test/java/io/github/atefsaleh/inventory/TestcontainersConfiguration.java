package io.github.atefsaleh.inventory;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts a real PostgreSQL in Docker for integration tests.
 * {@code @ServiceConnection} wires its URL/username/password into the datasource,
 * so tests do not need the DB_* environment variables.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	/** Pinned to the same major version as docker-compose.yml, never "latest". */
	static final String POSTGRES_IMAGE = "postgres:18-alpine";

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse(POSTGRES_IMAGE));
	}

}
