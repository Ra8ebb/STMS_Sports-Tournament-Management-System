package com.stms.config;

import com.stms.model.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** Issues signed access tokens (JWT, HS256) whose subject is the user id. */
@Component
public class TokenIssuer {

    private final JwtEncoder encoder;
    private final Duration lifetime;

    public TokenIssuer(JwtEncoder encoder, @Value("${stms.jwt.lifetime-hours:8}") long lifetimeHours) {
        this.encoder = encoder;
        this.lifetime = Duration.ofHours(lifetimeHours);
    }

    public String issue(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("stms")
                .subject(String.valueOf(user.getUserId()))
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .claim("name", user.getFullName())
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public long lifetimeSeconds() {
        return lifetime.toSeconds();
    }
}
