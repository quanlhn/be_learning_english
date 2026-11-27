package com.learningenglish.account;

import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.security.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AccessTokenTest {
    @Test void expirationIsExclusiveAndRevocationIsImmediate() {
        var start=Instant.parse("2030-01-01T00:00:00Z");
        var token=new AccessToken("a".repeat(64),UUID.randomUUID(),start,start.plusSeconds(3600));
        assertThat(token.valid(start.plusSeconds(3599))).isTrue();
        assertThat(token.valid(start.plusSeconds(3600))).isFalse();
        token.revoke();assertThat(token.valid(start.plusSeconds(1))).isFalse();
    }
    @Test void digestAndResponseRepresentationDoNotRevealRawToken() {
        String raw="example-private-token-for-representation";
        assertThat(AccessTokenService.hash(raw)).hasSize(64).isNotEqualTo(raw);
        var response=new AuthenticationResponse(null,NavigationTarget.TODAY,raw,"Bearer",3600,Instant.EPOCH);
        assertThat(response.toString()).doesNotContain(raw);
    }
}
