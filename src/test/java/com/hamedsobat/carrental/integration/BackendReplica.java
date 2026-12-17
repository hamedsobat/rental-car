package com.hamedsobat.carrental.integration;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;

record BackendReplica(int port, Process process, Path log) implements AutoCloseable {
    static BackendReplica start(PostgreSQLContainer database, String issuer, String signingSecret) throws IOException {
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }

        Path jar = Path.of(System.getProperty("backend.jar"));
        Path log = Files.createTempFile(jar.getParent(), "replica-", ".log");
        Process process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", jar.toString(),
                "--server.port=" + port,
                "--app.auth.mode=password",
                "--app.auth.issuer=" + issuer,
                "--app.auth.secret=" + signingSecret,
                "--spring.datasource.url=" + database.getJdbcUrl(),
                "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(),
                "--spring.rabbitmq.password=unused",
                "--app.outbox.enabled=false")
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        return new BackendReplica(port, process, log);
    }

    void awaitReadiness() {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/health/readiness"))
                    .timeout(Duration.ofSeconds(1)).build();
            await().alias("backend replica readiness (log: " + log + ")")
                    .atMost(Duration.ofSeconds(20)).until(() -> {
                        if (!process.isAlive()) {
                            throw new IllegalStateException(Files.readString(log));
                        }
                        try {
                            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
                        } catch (IOException notReady) {
                            return false;
                        }
                    });
        }
    }

    @Override
    public void close() throws InterruptedException {
        process.destroy();
        try {
            if (!process.waitFor(5, SECONDS)) {
                process.destroyForcibly().waitFor(5, SECONDS);
            }
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}
