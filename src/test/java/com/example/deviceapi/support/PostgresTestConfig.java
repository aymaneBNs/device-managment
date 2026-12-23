package com.example.deviceapi.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;

/**
 * One throwaway PostgreSQL for the whole test run. {@code @ServiceConnection} points the datasource at it,
 * so the tests need nothing but Docker (no compose, no fixed port, no leftover data).
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine")
                // The default wait only reads the container log. Docker running in a VM (Colima, remote hosts)
                // publishes the mapped port a moment later, so also wait until it answers from this machine,
                // otherwise Flyway can start before the port is reachable.
                .waitingFor(new WaitAllStrategy()
                        .withStrategy(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2))
                        .withStrategy(Wait.forListeningPort()));
    }
}
