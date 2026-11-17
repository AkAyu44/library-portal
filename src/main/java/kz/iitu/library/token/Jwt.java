package kz.iitu.library.token;

import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Lab 11, task A: a compact JWT taken apart. Nothing here proves anything — {@link #parse} only decodes
 * the three Base64URL parts, which is exactly what anybody can do to any token. Trust comes from
 * {@link TokenValidator}, which checks the signature and the claims.
 */
public record Jwt(String raw, List<String> parts, Map<String, Object> header,
                  Map<String, Object> payload, byte[] signature) {

    static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    /** The bytes that are signed: «header.payload», exactly as they appear in the compact form. */
    public String signingInput() {
        return parts.get(0) + "." + parts.get(1);
    }

    public static String encode(byte[] bytes) {
        return ENCODER.encodeToString(bytes);
    }

    public static String encodeJson(Map<String, ?> json) {
        return encode(JSON.writeValueAsString(json).getBytes(StandardCharsets.UTF_8));
    }

    /** @throws MalformedTokenException if the text is not three Base64URL parts with JSON in the first two */
    @SuppressWarnings("unchecked")
    public static Jwt parse(String token) {
        if (token == null || token.isBlank()) {
            throw new MalformedTokenException("the token is empty");
        }
        String compact = token.trim();
        String[] pieces = compact.split("\\.", -1);
        if (pieces.length != 3) {
            throw new MalformedTokenException("a compact JWT has 3 parts separated by dots, this has " + pieces.length);
        }
        try {
            Map<String, Object> header = JSON.readValue(DECODER.decode(pieces[0]), Map.class);
            Map<String, Object> payload = JSON.readValue(DECODER.decode(pieces[1]), Map.class);
            byte[] signature = pieces[2].isEmpty() ? new byte[0] : DECODER.decode(pieces[2]);
            return new Jwt(compact, List.of(pieces), header, payload, signature);
        } catch (RuntimeException ex) {
            throw new MalformedTokenException("the parts are not Base64URL-encoded JSON");
        }
    }

    public static class MalformedTokenException extends RuntimeException {
        public MalformedTokenException(String message) {
            super(message);
        }
    }
}
