package org.example.apigateway.service;

import org.example.apigateway.dto.AuthCredentialsRequestDTO;
import org.example.apigateway.dto.CredentialsResponseDTO;
import org.example.apigateway.dto.TokenValidationRequestDTO;
import org.example.apigateway.dto.TokenValidationResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceClient {

    private final WebClient webClient;

    @Value("${services.auth.url}")
    private String authServiceUrl;

    @Value("${services.auth.api-key:internal-auth-key-12345}")  // Добавить
    private String apiKey;

    public Mono<CredentialsResponseDTO> createCredentials(AuthCredentialsRequestDTO request) {
        log.info("Creating credentials in AuthService for user: {}", request.getLogin());

        return webClient.post()
                .uri(authServiceUrl + "/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(CredentialsResponseDTO.class)
                .doOnSuccess(response ->
                        log.info("Credentials created successfully for userId: {}", response.getUserId()))
                .doOnError(error ->
                        log.error("Failed to create credentials for user {}: {}",
                                request.getLogin(), error.getMessage()));
    }


    public Mono<TokenValidationResponseDTO> validateToken(String token) {
        log.debug("Validating token through AuthService");

        return webClient.post()
                .uri(authServiceUrl + "/api/v1/auth/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new TokenValidationRequestDTO(token))
                .retrieve()
                .bodyToMono(TokenValidationResponseDTO.class)
                .doOnError(error ->
                        log.error("Token validation failed: {}", error.getMessage()));
    }

    public Mono<Void> deleteCredentials(Long userId) {
        log.info("Deleting credentials for userId: {} (rollback)", userId);

        return webClient.delete()
                .uri(authServiceUrl + "/api/v1/auth/credentials/{userId}", userId)  // Убрать /internal/
                .header("X-API-Key", apiKey)  // Использовать из конфигурации
                .retrieve()
                .toBodilessEntity()
                .then()
                .doOnSuccess(v ->
                        log.info("Credentials deleted for userId: {}", userId))
                .doOnError(error ->
                        log.error("Failed to delete credentials for userId {}: {}",
                                userId, error.getMessage()));
    }

    public Mono<CredentialsResponseDTO> login(String login, String password) {
        log.info("Login attempt for user: {}", login);

        return webClient.post()
                .uri(authServiceUrl + "/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new LoginRequest(login, password))
                .retrieve()
                .bodyToMono(CredentialsResponseDTO.class)
                .doOnSuccess(response ->
                        log.info("Login successful for userId: {}", response.getUserId()))
                .doOnError(error ->
                        log.error("Login failed for user {}: {}", login, error.getMessage()));
    }

    public Mono<CredentialsResponseDTO> refreshToken(String refreshToken) {
        log.debug("Refreshing token");

        return webClient.post()
                .uri(authServiceUrl + "/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new TokenRefreshRequest(refreshToken))
                .retrieve()
                .bodyToMono(CredentialsResponseDTO.class)
                .doOnError(error ->
                        log.error("Token refresh failed: {}", error.getMessage()));
    }

    private record LoginRequest(String login, String password) {}
    private record TokenRefreshRequest(String refreshToken) {}
}