package com.learningenglish.account;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.security.JwtAccessTokenCodec;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class JwtAccessTokenCodecTest {
    private static final Instant NOW=Instant.parse("2030-01-01T00:00:00Z");
    private static final String SECRET=Base64.getEncoder().encodeToString("test-only-independent-jwt-key-32-bytes".getBytes(StandardCharsets.UTF_8));
    private final ObjectMapper mapper=new ObjectMapper();
    private final AccountResponse account=new AccountResponse(UUID.randomUUID(),"learner@example.com",null,Map.of(),Map.of(),false);
    private JwtAccessTokenCodec codec(Instant time) { return new JwtAccessTokenCodec(mapper,Clock.fixed(time,ZoneOffset.UTC),SECRET); }
    private String token() { return codec(NOW).issue(account,NOW,NOW.plusSeconds(3600)); }

    @Test void signedJwtContainsOnlyDocumentedUserAndStandardClaims() throws Exception {
        String token=token();String[] parts=token.split("\\.");
        assertThat(parts).hasSize(3);
        var header=mapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
        assertThat(header.path("alg").asText()).isEqualTo("HS256");
        var claims=mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
        assertThat(claims.size()).isEqualTo(8);
        assertThat(claims.path("sub").asText()).isEqualTo(account.id().toString());
        assertThat(claims.path("email").asText()).isEqualTo(account.email());
        assertThat(claims.path("roles").get(0).asText()).isEqualTo("LEARNER");
        assertThat(claims.path("exp").asLong()-claims.path("iat").asLong()).isEqualTo(3600);
        assertThat(codec(NOW).verify(token)).contains(account.id());
        // Independent JCA verification of the emitted signature, not the codec verifier.
        assertThat(token).isEqualTo(sign(parts[0],parts[1]));
        assertThat(token()).isNotEqualTo(token);
    }
    @Test void expiryIsExclusiveAndFutureIssuedTokensAreRejected() {
        String token=token();
        assertThat(codec(NOW.plusSeconds(3599)).verify(token)).contains(account.id());
        assertThat(codec(NOW.plusSeconds(3600)).verify(token)).isEmpty();
        assertThat(codec(NOW.minusSeconds(1)).verify(token)).isEmpty();
    }
    @Test void tamperingAndWrongSigningKeyAreRejected() {
        String[] parts=token().split("\\.");
        assertThat(codec(NOW).verify(parts[0]+"."+encode("{}")+"."+parts[2])).isEmpty();
        var other=new JwtAccessTokenCodec(mapper,Clock.fixed(NOW,ZoneOffset.UTC),Base64.getEncoder().encodeToString(new byte[32]));
        assertThat(other.verify(token())).isEmpty();
    }
    @Test void unsignedWrongAlgorithmsAndHeaderExtensionsAreRejected() throws Exception {
        String payload=token().split("\\.")[1];
        for(String header:List.of("{\"alg\":\"none\",\"typ\":\"JWT\"}","{\"alg\":\"HS512\",\"typ\":\"JWT\"}",
                "{\"alg\":\"HS256\",\"typ\":\"JWT\",\"jku\":\"https://example.com/key\"}")) {
            assertThat(codec(NOW).verify(sign(encode(header),payload))).isEmpty();
        }
        assertThat(codec(NOW).verify(token().substring(0,token().lastIndexOf('.')+1))).isEmpty();
    }
    @Test void correctlySignedButInvalidOrMissingClaimsAreRejected() throws Exception {
        String[] parts=token().split("\\.");
        var original=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
        for(String field:List.of("iss","aud","sub","email","roles","iat","exp","jti")) {
            var missing=original.deepCopy();missing.remove(field);
            assertThat(codec(NOW).verify(sign(parts[0],encode(mapper.writeValueAsString(missing))))).as(field).isEmpty();
        }
        for(String field:List.of("iss","aud","sub","email","roles","iat","exp","jti")) {
            var invalid=original.deepCopy();invalid.put(field,field.equals("email")?"":"invalid");
            assertThat(codec(NOW).verify(sign(parts[0],encode(mapper.writeValueAsString(invalid))))).as(field).isEmpty();
        }
        var admin=original.deepCopy();admin.putArray("roles").add("ADMIN");
        assertThat(codec(NOW).verify(sign(parts[0],encode(mapper.writeValueAsString(admin))))).isEmpty();
    }
    @Test void duplicateClaimsTrailingJsonAndUnsupportedClaimsAreRejected() throws Exception {
        String[] parts=token().split("\\.");String json=new String(Base64.getUrlDecoder().decode(parts[1]),StandardCharsets.UTF_8);
        for(String malformed:List.of(json+"{}",json.replaceFirst("\\{","{\"iss\":\"evil\","),json.substring(0,json.length()-1)+",\"nbf\":9999999999}")) {
            assertThat(codec(NOW).verify(sign(parts[0],encode(malformed)))).isEmpty();
        }
    }
    @Test void malformedOversizedAndNonCanonicalTokensAreRejected() {
        for(String token:List.of("", "a.b.c", "old-opaque-token", "a".repeat(4097), token()+"=", token()+".extra")) {
            assertThat(codec(NOW).verify(token)).isEmpty();
        }
        assertThat(codec(NOW).verify(null)).isEmpty();
    }
    @Test void missingMalformedAndShortSecretsFailWithoutRevealingSecret() {
        for(String secret:List.of("", "private-not-base64!",Base64.getEncoder().encodeToString(new byte[16]))) {
            assertThatThrownBy(()->new JwtAccessTokenCodec(mapper,Clock.systemUTC(),secret))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("JWT_SECRET must be Base64 encoding at least 32 random bytes.");
        }
    }
    private static String encode(String value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8)); }
    private static String sign(String header,String payload) throws Exception {
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(Base64.getDecoder().decode(SECRET),"HmacSHA256"));
        String input=header+"."+payload;
        return input+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(input.getBytes(StandardCharsets.US_ASCII)));
    }
}
