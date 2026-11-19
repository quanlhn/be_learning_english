package com.learningenglish.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 8, max = 128) String password) {

    public RegistrationRequest {
        email = EmailAddress.normalize(email);
    }

    @Override
    public String toString() {
        return "RegistrationRequest[redacted]";
    }
}
