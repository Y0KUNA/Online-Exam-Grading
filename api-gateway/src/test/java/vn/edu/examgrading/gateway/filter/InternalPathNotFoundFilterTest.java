package vn.edu.examgrading.gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

@SuppressWarnings("null")
class InternalPathNotFoundFilterTest {
    @Test void internalPathReturnsNotFound() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/internal/v1/secret").build());
        new InternalPathNotFoundFilter().filter(exchange, ignored -> Mono.empty()).block();
        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
    }

    @Test void internalPrefixVariantsReturnNotFound() {
        var filter = new InternalPathNotFoundFilter();
        for (String path : new String[]{"/internal/v1/submissions", "/internal/v1/grading/exams/x/scale"}) {
            var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
            filter.filter(exchange, ignored -> Mono.empty()).block();
            assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode(), path);
        }
    }

    @Test void publicPathPassesThrough() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/reviews").build());
        var chained = new boolean[]{false};
        new InternalPathNotFoundFilter().filter(exchange, ignored -> { chained[0] = true; return Mono.empty(); }).block();
        assertEquals(true, chained[0]);
        assertEquals(null, exchange.getResponse().getStatusCode());
    }
}
