package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.finflow.common.correlation.CorrelationId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;

@AutoConfigureMetrics
@ExtendWith(OutputCaptureExtension.class)
class ObservabilityIT extends AbstractPostgresIT {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void reportsReadiness() throws IOException, InterruptedException {
        assertThat(get("/actuator/health/readiness", null).statusCode()).isEqualTo(200);
    }

    @Test
    void exposesPrometheusMetrics() throws IOException, InterruptedException {
        HttpResponse<String> response = get("/actuator/prometheus", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    void echoesAndLogsCorrelationId(CapturedOutput output) throws IOException, InterruptedException {
        HttpResponse<String> response = get("/no-such-resource", "m0-test-123");

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue(CorrelationId.HEADER)).contains("m0-test-123");
        // CorrelationIdFilter logs after chain.doFilter returns, which can trail socket flush on fast 401 responses.
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (!output.getOut().contains("request completed method=GET status=401")
                && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertThat(output.getOut())
                .contains("\"correlationId\":\"m0-test-123\"")
                .contains("request completed method=GET status=401");
    }

    private HttpResponse<String> get(String path, String correlationId)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (correlationId != null) {
            request.header(CorrelationId.HEADER, correlationId);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
