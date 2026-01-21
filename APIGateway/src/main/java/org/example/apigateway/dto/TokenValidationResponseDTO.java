package org.example.apigateway.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class TokenValidationResponseDTO {
    private boolean valid;
    private Long userId;
    private String role;
    private String username;
    private String message;
}