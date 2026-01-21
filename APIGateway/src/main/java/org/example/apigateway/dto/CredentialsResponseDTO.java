package org.example.apigateway.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class CredentialsResponseDTO {
    private Long userId;
    private String accessToken;
    private String refreshToken;
}
