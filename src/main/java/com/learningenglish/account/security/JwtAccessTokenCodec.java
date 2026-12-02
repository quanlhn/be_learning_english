package com.learningenglish.account.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.AccountResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Fixed HS256 application access-token profile; not a general-purpose JOSE processor. */
@Component
public class JwtAccessTokenCodec {
    private static final Base64.Encoder ENCODER=Base64.getUrlEncoder().withoutPadding();
    private static final String HEADER=encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    private static final String ISSUER="be-learning-english";
    private static final String AUDIENCE="be-learning-english-api";
    private final SecretKeySpec key;
    private final ObjectMapper mapper;
    private final Clock clock;

    public JwtAccessTokenCodec(ObjectMapper mapper,Clock clock,@Value("${app.auth.jwt-secret:}") String secret) {
        byte[] bytes;
        try { bytes=Base64.getDecoder().decode(secret); }
        catch(IllegalArgumentException invalid) { throw new IllegalArgumentException("JWT_SECRET must be Base64 encoding at least 32 random bytes."); }
        if(bytes.length<32) { throw new IllegalArgumentException("JWT_SECRET must be Base64 encoding at least 32 random bytes."); }
        this.key=new SecretKeySpec(bytes,"HmacSHA256");
        this.mapper=mapper.copy().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.clock=clock;
    }

    public String issue(AccountResponse account,Instant issued,Instant expires) {
        try {
            var claims=Map.of("iss",ISSUER,"aud",AUDIENCE,"sub",account.id().toString(),
                    "email",account.email(),"roles",account.roles().stream().map(Enum::name).sorted().toList(),"iat",issued.getEpochSecond(),
                    "exp",expires.getEpochSecond(),"jti",UUID.randomUUID().toString());
            String input=HEADER+"."+encode(mapper.writeValueAsBytes(claims));
            return input+"."+encode(sign(input));
        } catch(java.io.IOException impossible) { throw new IllegalStateException("Cannot encode access token."); }
    }

    public Optional<UUID> verify(String token) {
        if(token==null||token.length()>4096) { return Optional.empty(); }
        String[] parts=token.split("\\.",-1);
        // Only accept the exact header emitted by this application: no alg negotiation,
        // unprotected tokens, external keys, critical extensions or alternate token types.
        if(parts.length!=3||!HEADER.equals(parts[0])) { return Optional.empty(); }
        try {
            byte[] signature=decode(parts[2]);
            if(signature.length!=32||!MessageDigest.isEqual(sign(parts[0]+"."+parts[1]),signature)) { return Optional.empty(); }
            JsonNode claims=mapper.readTree(decode(parts[1]));
            long now=clock.instant().getEpochSecond();
            if(claims==null||!claims.isObject()||claims.size()!=8||!text(claims,"iss",ISSUER)||!text(claims,"aud",AUDIENCE)
                    ||!claims.path("sub").isTextual()||!claims.path("jti").isTextual()
                    ||!claims.path("email").isTextual()||claims.path("email").asText().isBlank()
                    ||!validRoles(claims.path("roles"))
                    ||!seconds(claims.path("iat"))||!seconds(claims.path("exp"))) { return Optional.empty(); }
            long issued=claims.get("iat").longValue(),expires=claims.get("exp").longValue();
            if(issued>now||expires<=now||expires<=issued) { return Optional.empty(); }
            UUID owner=UUID.fromString(claims.get("sub").textValue());
            if(!owner.toString().equals(claims.get("sub").textValue())) { return Optional.empty(); }
            UUID.fromString(claims.get("jti").textValue());
            return Optional.of(owner);
        } catch(java.io.IOException|IllegalArgumentException invalid) { return Optional.empty(); }
    }

    private static boolean seconds(JsonNode value) { return value.isIntegralNumber()&&value.canConvertToLong(); }
    private boolean validRoles(JsonNode roles) {
        return roles.equals(mapper.valueToTree(List.of("LEARNER"))) || roles.equals(mapper.valueToTree(List.of("ADMIN","LEARNER")));
    }
    private static boolean text(JsonNode claims,String name,String expected) { return claims.path(name).isTextual()&&expected.equals(claims.get(name).textValue()); }
    private static String encode(byte[] bytes) { return ENCODER.encodeToString(bytes); }
    private static byte[] decode(String encoded) {
        byte[] decoded=Base64.getUrlDecoder().decode(encoded);
        if(!encode(decoded).equals(encoded)) { throw new IllegalArgumentException("Non-canonical token encoding."); }
        return decoded;
    }
    private byte[] sign(String input) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256");mac.init(key);
            return mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
        } catch(GeneralSecurityException unavailable) { throw new IllegalStateException("JWT signing unavailable."); }
    }
}
