package com.strideshop.identity.infrastructure.security;

import java.time.Clock;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.strideshop.identity.infrastructure.config.AuthProperties;

import lombok.extern.slf4j.Slf4j;

/** Khóa, bên ký và bên kiểm access token (M4 plan D-3). */
@Slf4j
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class JwtConfig {

    static final String ISSUER = "strideshop";

    /** Đồng hồ các máy lệch nhau một chút vẫn chấp nhận. */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(5);

    @Bean
    RSAKey jwtKey(AuthProperties properties) {
        String pem = properties.getJwtPrivateKey();
        if (pem != null && !pem.isBlank()) {
            return JwtKeys.parse(pem);
        }
        if (!properties.isGenerateMissingKey()) {
            throw new IllegalStateException(
                    "JWT_PRIVATE_KEY is not set. Every instance must sign with the same key, so one"
                            + " is only generated on the local and test profiles.");
        }
        log.warn("auth.jwt-key=GENERATED: access tokens stop working when this process restarts");
        return JwtKeys.generate();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey key) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
    }

    /**
     * Chỉ nhận RS256 với đúng khóa này: token tự khai {@code alg: none} hay thuật toán khác bị từ
     * chối trước khi đọc nội dung.
     */
    @Bean
    JwtDecoder jwtDecoder(RSAKey key, Clock clock) throws JOSEException {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                        .signatureAlgorithm(SignatureAlgorithm.RS256)
                        .build();
        JwtTimestampValidator notExpired = new JwtTimestampValidator(CLOCK_SKEW);
        notExpired.setClock(clock);
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(notExpired, new JwtIssuerValidator(ISSUER)));
        return decoder;
    }
}
