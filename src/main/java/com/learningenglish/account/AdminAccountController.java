package com.learningenglish.account;

import java.security.Principal;
import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminAccountController {
    private final AdminAccountService admins;
    public AdminAccountController(AdminAccountService admins) { this.admins=admins; }
    @PostMapping("/api/admin/accounts") @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(Principal principal,@Valid @RequestBody RegistrationRequest request) {
        return admins.create(UUID.fromString(principal.getName()),request);
    }
    @PostMapping("/api/auth/admin/bootstrap") @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse bootstrap(@RequestHeader(value="X-Admin-Bootstrap-Secret",required=false) String secret,
            @Valid @RequestBody RegistrationRequest request) { return admins.bootstrap(secret,request); }
}
