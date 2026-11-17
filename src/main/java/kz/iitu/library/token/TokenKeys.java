package kz.iitu.library.token;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lab 11: the signing keys of the training authorization server. A key pair is generated at start-up and
 * kept in memory: restarting the application invalidates every token (a real server loads the key from a
 * keystore or a KMS). The public half is published as a JWKS so a resource server can verify without
 * sharing any secret. A second, foreign key pair exists only to build the «signed by somebody else» negative case.
 */
@Component
public class TokenKeys {

    public static final String KEY_ID = "library-key-01";
    public static final String ALGORITHM = "RS256";

    private final KeyPair own = generate();
    private final KeyPair foreign = generate();

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("RSA is not available", ex);
        }
    }

    public byte[] sign(String signingInput) {
        return sign(signingInput, own.getPrivate());
    }

    public byte[] signWithForeignKey(String signingInput) {
        return sign(signingInput, foreign.getPrivate());
    }

    private static byte[] sign(String input, PrivateKey key) {
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(key);
            signature.update(input.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            return signature.sign();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** RSASSA-PKCS1-v1_5 with SHA-256 against the trusted public key; any malformed signature is simply «false». */
    public boolean verify(String signingInput, byte[] signatureBytes) {
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(own.getPublic());
            signature.update(signingInput.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            return signature.verify(signatureBytes);
        } catch (GeneralSecurityException ex) {
            return false;
        }
    }

    public PublicKey publicKey() {
        return own.getPublic();
    }

    /** The JWK Set document (RFC 7517) served at /oauth2/jwks. */
    public Map<String, Object> jwks() {
        RSAPublicKey key = (RSAPublicKey) own.getPublic();
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        jwk.put("use", "sig");
        jwk.put("alg", ALGORITHM);
        jwk.put("kid", KEY_ID);
        jwk.put("n", Jwt.encode(unsigned(key.getModulus())));
        jwk.put("e", Jwt.encode(unsigned(key.getPublicExponent())));
        return Map.of("keys", List.of(jwk));
    }

    private static byte[] unsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] trimmed = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, trimmed, 0, trimmed.length);
            return trimmed;
        }
        return bytes;
    }
}
