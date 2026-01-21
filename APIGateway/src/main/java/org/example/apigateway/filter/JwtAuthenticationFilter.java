package org.example.apigateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.apigateway.dto.TokenValidationResponseDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Component
@Slf4j
public class JwtAuthenticationFilter extends AbstractGatewayFilterFactory<JwtAuthenticationFilter.Config> {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${app.jwt.validation-endpoint}")
    private String validationEndpoint;

    private static final List<String> EXCLUDED_PATHS = Arrays.asList(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/auth/validate",
            "/actuator/health",
            "/actuator/health/**"
    );

    public JwtAuthenticationFilter(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        super(Config.class);
        this.webClient = webClientBuilder.baseUrl("").build(); // Убираем baseUrl
        this.objectMapper = objectMapper;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            String path = request.getPath().toString();
            log.debug("=== GATEWAY JWT FILTER ===");
            log.debug("Path: {}", path);
            log.debug("Method: {}", request.getMethod());
            log.debug("Headers: {}", request.getHeaders());

            if (isExcludedPath(path)) {
                log.debug("Path {} is excluded from JWT validation", path);
                return chain.filter(exchange);
            }

            String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                log.warn("Missing or invalid Authorization header for path: {}", path);
                return unauthorizedResponse(exchange, "Missing or invalid Authorization header");
            }

            String token = authHeader.substring(7);
            log.debug("Token extracted (first 20 chars): {}...",
                    token.length() > 20 ? token.substring(0, 20) : token);

            return validateToken(token)
                    .flatMap(validationResponse -> {
                        log.debug("Token validation response: {}", validationResponse);

                        if (!validationResponse.isValid()) {
                            log.warn("Token validation failed: {}", validationResponse.getMessage());
                            return unauthorizedResponse(exchange, validationResponse.getMessage());
                        }

                        ServerHttpRequest modifiedRequest = request.mutate()
                                .header("X-User-Id", validationResponse.getUserId().toString())
                                .header("X-User-Role", validationResponse.getRole())
                                .header("X-User-Username", validationResponse.getUsername())
                                .header("X-Authenticated", "true")
                                .build();

                        log.debug("Adding headers to request:");
                        log.debug("  X-User-Id: {}", validationResponse.getUserId());
                        log.debug("  X-User-Role: {}", validationResponse.getRole());
                        log.debug("  X-User-Username: {}", validationResponse.getUsername());

                        return chain.filter(exchange.mutate().request(modifiedRequest).build());
                    })
                    .onErrorResume(e -> {
                        log.error("Token validation error: {}", e.getMessage(), e);
                        return unauthorizedResponse(exchange, "Token validation failed: " + e.getMessage());
                    });
        };
    }

    private boolean isExcludedPath(String path) {
        return EXCLUDED_PATHS.stream().anyMatch(path::startsWith);
    }

    private Mono<TokenValidationResponseDTO> validateToken(String token) {
        log.debug("Validating token at endpoint: {}", validationEndpoint);

        return webClient.post()
                .uri(validationEndpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new TokenValidationRequest(token))
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> {
                            log.error("Validation endpoint returned error: {}", response.statusCode());
                            return Mono.error(new RuntimeException("Validation endpoint error: " + response.statusCode()));
                        })
                .bodyToMono(TokenValidationResponseDTO.class)
                .doOnSuccess(response -> log.debug("Token validation successful"))
                .doOnError(error -> log.error("Token validation failed: {}", error.getMessage()));
    }

    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        try {
            String errorBody = objectMapper.writeValueAsString(new ErrorResponse(
                    HttpStatus.UNAUTHORIZED.value(),
                    "Unauthorized",
                    message,
                    System.currentTimeMillis()
            ));

            log.debug("Sending unauthorized response: {}", errorBody);

            DataBuffer buffer = response.bufferFactory()
                    .wrap(errorBody.getBytes(StandardCharsets.UTF_8));
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) {
            log.error("Error creating error response: {}", e.getMessage());
            return response.setComplete();
        }
    }

    public static class Config {

    }

    private record TokenValidationRequest(String token) {}
    private record ErrorResponse(int status, String error, String message, long timestamp) {}
}