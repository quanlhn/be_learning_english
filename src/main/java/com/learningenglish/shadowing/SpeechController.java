package com.learningenglish.shadowing;

import java.security.Principal;
import java.util.UUID;
import com.learningenglish.shadowing.ShadowingDtos.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/speech")
@SecurityRequirement(name="bearerAuth")
public class SpeechController {
    private final SpeechConsentService consents;
    public SpeechController(SpeechConsentService consents) { this.consents=consents; }
    @GetMapping("/capabilities")
    public Capabilities capabilities(Principal p) { return consents.capabilities(owner(p)); }
    @PutMapping("/consents/{purpose}")
    public Capabilities agree(Principal p,@PathVariable ConsentPurpose purpose,@Valid @RequestBody ConsentRequest request) { return consents.agree(owner(p),purpose,request.noticeVersion()); }
    @DeleteMapping("/consents/{purpose}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(Principal p,@PathVariable ConsentPurpose purpose) { consents.withdraw(owner(p),purpose); }
    private static UUID owner(Principal p) { return UUID.fromString(p.getName()); }
}
