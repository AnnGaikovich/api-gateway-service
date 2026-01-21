package org.example.apigateway.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.Getter;
import lombok.Setter;
import org.example.apigateway.authservice.enums.Role;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

@Getter
@Setter
public class CustomRegisterRequestDTO {
    @NotBlank @Email
    private String login;

    @NotBlank
    private String password;

    @NotNull
    private Role role;

    @NotBlank
    private String name;

    @NotBlank
    private String surname;

    @NotNull @Past
    @JsonFormat(pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate birthDate;

    private Boolean active = true;
}