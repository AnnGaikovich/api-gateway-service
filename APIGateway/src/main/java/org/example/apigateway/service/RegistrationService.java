package org.example.apigateway.service;

import org.example.apigateway.dto.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class RegistrationService {

    private final AuthServiceClient authServiceClient;

    @CircuitBreaker(name = "registrationService", fallbackMethod = "registrationFallback")
    @Retry(name = "registrationService", fallbackMethod = "registrationFallback")
    public Mono<JwtResponseDTO> registerUser(CustomRegisterRequestDTO request) {
        log.info("Starting custom registration for user: {}", request.getLogin());

        return authServiceClient.createCredentials(
                        new AuthCredentialsRequestDTO(
                                request.getLogin(),
                                request.getPassword(),
                                request.getRole(),
                                request.getName(),
                                request.getSurname(),
                                request.getBirthDate(),
                                request.getActive()
                        ))
                .map(credentials -> new JwtResponseDTO(
                        credentials.getAccessToken(),
                        credentials.getRefreshToken(),
                        "Bearer",
                        3600000L,
                        credentials.getUserId(),
                        request.getRole().name()
                ))
                .doOnSuccess(response ->
                        log.info("Registration completed successfully for userId: {}",
                                response.getUserId()))
                .doOnError(error ->
                        log.error("Registration failed for user {}: {}",
                                request.getLogin(), error.getMessage()));
    }

    public static class RegistrationException extends RuntimeException {
        private final Long userId;

        public RegistrationException(String message, Long userId) {
            super(message);
            this.userId = userId;
        }

    }

    public static class ServiceUnavailableException extends RuntimeException {
        public ServiceUnavailableException(String message) {
            super(message);
        }
    }
}