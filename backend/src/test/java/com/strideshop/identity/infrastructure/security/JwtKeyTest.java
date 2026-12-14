package com.strideshop.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPairGenerator;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.nimbusds.jose.jwk.RSAKey;
import com.strideshop.identity.infrastructure.config.AuthProperties;

/** M4 plan D-3: where the signing key comes from. */
class JwtKeyTest {

    private final JwtConfig config = new JwtConfig();

    @Test
    void pem_isReadWithOrWithoutHeadersAndLineBreaks() throws Exception {
        byte[] der = pkcs8(2048);
        String oneLine = Base64.getEncoder().encodeToString(der);
        String pem =
                "-----BEGIN PRIVATE KEY-----\n"
                        + Base64.getMimeEncoder().encodeToString(der)
                        + "\n-----END PRIVATE KEY-----\n";

        RSAKey key = JwtKeys.parse(pem);

        assertThat(key.isPrivate()).isTrue();
        assertThat(JwtKeys.parse(oneLine)).isEqualTo(key);
        assertThat(JwtKeys.parse(pem.replace("\n", "\\n")))
                .isEqualTo(key); // as some hosts store it
        assertThat(key.getKeyID()).isNotBlank();
    }

    @Test
    void badKey_stopsTheStart_withoutRepeatingIt() throws Exception {
        assertThatThrownBy(() -> JwtKeys.parse("not-a-key-but-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY")
                .hasMessageNotContaining("secret")
                .hasNoCause();
        String weak = Base64.getEncoder().encodeToString(pkcs8(1024));
        assertThatThrownBy(() -> JwtKeys.parse(weak))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2048");
    }

    @Test
    void missingKey_isOnlyGeneratedWhereAllowed() {
        AuthProperties properties = new AuthProperties();

        assertThatThrownBy(() -> config.jwtKey(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY is not set");

        properties.setGenerateMissingKey(true);
        assertThat(config.jwtKey(properties)).isNotEqualTo(config.jwtKey(properties));
    }

    private static byte[] pkcs8(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair().getPrivate().getEncoded();
    }
}
