package com.strideshop.identity.infrastructure.security;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.RSAKey;

/**
 * Khóa ký access token (RS256). Server giữ khóa riêng để ký; ai có khóa công khai cũng kiểm được
 * chữ ký nhưng không ký được. Message lỗi không bao giờ chứa nội dung khóa.
 */
final class JwtKeys {

    private static final int MIN_BITS = 2048;

    private JwtKeys() {}

    static RSAKey generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(MIN_BITS);
            KeyPair pair = generator.generateKeyPair();
            return toJwk((RSAPublicKey) pair.getPublic(), (RSAPrivateCrtKey) pair.getPrivate());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA is always available", e);
        }
    }

    /** {@code pem}: PKCS#8, có hay không có dòng BEGIN/END và xuống dòng đều được. */
    static RSAKey parse(String pem) {
        RSAPrivateCrtKey privateKey;
        RSAPublicKey publicKey;
        try {
            String base64 = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\\\n|\\s", "");
            KeyFactory rsa = KeyFactory.getInstance("RSA");
            privateKey =
                    (RSAPrivateCrtKey)
                            rsa.generatePrivate(
                                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
            publicKey =
                    (RSAPublicKey)
                            rsa.generatePublic(
                                    new RSAPublicKeySpec(
                                            privateKey.getModulus(),
                                            privateKey.getPublicExponent()));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // không kèm e: message của nó có thể nhắc lại một phần nội dung khóa
            throw new IllegalStateException("JWT_PRIVATE_KEY is not an RSA key in PKCS#8 PEM");
        }
        if (publicKey.getModulus().bitLength() < MIN_BITS) {
            throw new IllegalStateException("JWT_PRIVATE_KEY needs at least " + MIN_BITS + " bits");
        }
        return toJwk(publicKey, privateKey);
    }

    private static RSAKey toJwk(RSAPublicKey publicKey, RSAPrivateCrtKey privateKey) {
        try {
            // kid = dấu vân tay của khóa: sau này đổi khóa thì biết token ký bằng khóa nào
            return new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyIDFromThumbprint()
                    .build();
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot compute the key id", e);
        }
    }
}
