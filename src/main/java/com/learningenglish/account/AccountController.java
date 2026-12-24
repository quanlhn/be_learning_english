package com.learningenglish.account;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@SecurityRequirement(name = "bearerAuth")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public AccountResponse profile(Principal principal) {
        return service.getProfile(UUID.fromString(principal.getName()));
    }

    @PutMapping("/me/learning-preferences")
    public AccountResponse replaceLearningPreferences(Principal principal,
            @Valid @RequestBody LearningPreferencesRequest request) {
        return service.replaceLearningPreferences(UUID.fromString(principal.getName()), request);
    }

    @PutMapping("/me/avatar")
    public AccountResponse chooseAvatar(Principal principal, @Valid @RequestBody AvatarRequest request) {
        return service.chooseAvatar(UUID.fromString(principal.getName()), request.avatar());
    }

    @GetMapping("/learning-options")
    public LearningOptionsResponse learningOptions() {
        return new LearningOptionsResponse(List.of(EnglishLevel.values()), List.of(StudyArea.values()));
    }
}
