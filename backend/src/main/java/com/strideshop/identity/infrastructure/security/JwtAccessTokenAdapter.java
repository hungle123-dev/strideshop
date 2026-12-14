package com.strideshop.identity.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.strideshop.identity.application.dto.AccessTokenView;
import com.strideshop.identity.application.port.driven.AccessTokenPort;
import com.strideshop.identity.domain.model.Account;

import lombok.RequiredArgsConstructor;

/**
 * Access token là JWT ký RS256, sống {@link #LIFETIME} (ADR-0003). Nội dung ai cũng đọc được (chỉ
 * là base64, không mã hóa), nên chỉ ghi id và vai trò, không ghi email.
 */
@Component
@RequiredArgsConstructor
public class JwtAccessTokenAdapter implements AccessTokenPort {

    static final Duration LIFETIME = Duration.ofMinutes(15);
    static final String ROLES_CLAIM = "roles";

    private final JwtEncoder encoder;
    private final Clock clock;

    @Override
    public AccessTokenView issue(Account account) {
        Instant now = Instant.now(clock);
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(JwtConfig.ISSUER)
                        .subject(account.getId().toString())
                        .claim(ROLES_CLAIM, List.of(account.getRole().name()))
                        .issuedAt(now)
                        .expiresAt(now.plus(LIFETIME))
                        .id(UUID.randomUUID().toString())
                        .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessTokenView(value, LIFETIME);
    }
}
