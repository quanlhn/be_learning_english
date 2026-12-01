package com.learningenglish.account;

import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.security.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AccessTokenTest {
    @Test void expirationIsExclusiveAndRevocationIsImmediate() {
        var start=Instant.parse("2030-01-01T00:00:00Z");
        var expires=start.plus(java.time.Duration.ofDays(30));
        var token=new AccessToken("a".repeat(64),UUID.randomUUID(),start,expires);
        assertThat(token.valid(expires.minusSeconds(1))).isTrue();
        assertThat(token.valid(expires)).isFalse();
        token.revoke();assertThat(token.valid(start.plusSeconds(1))).isFalse();
    }
    @Test void lifetimeOutsideOneSecondToThirtyDaysIsRejected() {
        for(var ttl:java.util.List.of(java.time.Duration.ZERO,java.time.Duration.ofDays(30).plusSeconds(1))) {
            assertThatThrownBy(()->new AccessTokenService(null,null,null,null,ttl,null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Access token TTL must be between one second and 30 days.");
        }
    }
    @Test void digestAndResponseRepresentationDoNotRevealRawToken() {
        String raw="example-private-token-for-representation";
        assertThat(AccessTokenService.hash(raw)).hasSize(64).isNotEqualTo(raw);
        var response=new AuthenticationResponse(null,NavigationTarget.TODAY,raw,"Bearer",3600,Instant.EPOCH);
        assertThat(response.toString()).doesNotContain(raw);
    }
}
