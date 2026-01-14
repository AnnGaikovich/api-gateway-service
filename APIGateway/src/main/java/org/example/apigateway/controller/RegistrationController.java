package org.example.apigateway.controller;

import org.example.apigateway.dto.CustomRegisterRequestDTO;
import org.example.apigateway.dto.JwtResponseDTO;
import org.example.apigateway.service.RegistrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Slf4j
public class RegistrationController {

    private final RegistrationService registrationService;

    @PostMapping("/register")
    public Mono<ResponseEntity<JwtResponseDTO>> register(@Valid @RequestBody CustomRegisterRequestDTO request) {
        log.info("Received registration request for user: {}", request.getLogin());

        return registrationService.registerUser(request)
                .map(ResponseEntity::ok)
                .onErrorResume(e -> {
                    if (e instanceof RegistrationService.RegistrationException) {
                        log.error("Registration failed: {}", e.getMessage());
                        return Mono.just(ResponseEntity
                                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(createErrorResponse("Registration failed")));
                    } else if (e instanceof RegistrationService.ServiceUnavailableException) {
                        return Mono.just(ResponseEntity
                                .status(HttpStatus.SERVICE_UNAVAILABLE)
                                .body(createErrorResponse("Service unavailable")));
                    } else {
                        return Mono.just(ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(createErrorResponse("Bad request")));
                    }
                });
    }

    private JwtResponseDTO createErrorResponse(String message) {

        JwtResponseDTO errorResponse = new JwtResponseDTO();
        errorResponse.setTokenType("Error");
        return errorResponse;
    }
}