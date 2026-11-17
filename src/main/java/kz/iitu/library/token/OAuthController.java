package kz.iitu.library.token;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lab 11, task C: the endpoints of the training authorization server. /oauth2/authorize is a browser
 * page behind the ordinary form login of lab 10 (the user authenticates there, then consents);
 * /oauth2/token is called by the client program, so it has no session and no CSRF token — its
 * protection is the one-time code plus the PKCE verifier.
 */
@Controller
public class OAuthController {

    private final AuthorizationServer server;
    private final Directory directory;
    private final TokenKeys keys;
    private final TokenSettings settings;

    public OAuthController(AuthorizationServer server, Directory directory, TokenKeys keys, TokenSettings settings) {
        this.server = server;
        this.directory = directory;
        this.keys = keys;
        this.settings = settings;
    }

    @GetMapping("/oauth2/authorize")
    public String authorize(@RequestParam Map<String, String> query, Authentication user,
                            HttpServletRequest request, Model model) {
        model.addAttribute("query", query);
        try {
            List<String> scopes = server.validateRequest(query.get("response_type"), query.get("client_id"),
                    query.get("redirect_uri"), query.get("scope"), query.get("state"),
                    query.get("code_challenge"), query.get("code_challenge_method"), callback(request));
            model.addAttribute("scopes", scopes);
            model.addAttribute("person", directory.forLogin(user.getName()));
            return "oauth/consent";
        } catch (AuthorizationServer.OAuthException ex) {
            // client_id / redirect_uri cannot be trusted, so the error is shown here, not sent to that address
            model.addAttribute("error", ex.error());
            model.addAttribute("description", ex.getMessage());
            return "oauth/error";
        }
    }

    @PostMapping("/oauth2/authorize")
    public String decide(@RequestParam Map<String, String> form, Authentication user,
                         HttpServletRequest request, Model model) {
        List<String> scopes;
        try {
            scopes = server.validateRequest("code", form.get("client_id"), form.get("redirect_uri"), form.get("scope"),
                    form.get("state"), form.get("code_challenge"), form.get("code_challenge_method"), callback(request));
        } catch (AuthorizationServer.OAuthException ex) {
            model.addAttribute("error", ex.error());
            model.addAttribute("description", ex.getMessage());
            return "oauth/error";
        }
        UriComponentsBuilder back = UriComponentsBuilder.fromUriString(form.get("redirect_uri"));
        if ("approve".equals(form.get("decision"))) {
            String code = server.approve(directory.forLogin(user.getName()).id(), form.get("client_id"),
                    form.get("redirect_uri"), scopes, form.get("code_challenge"), form.get("nonce"));
            back.queryParam("code", code);
        } else {
            back.queryParam("error", "access_denied");
        }
        back.queryParam("state", form.get("state"));
        return "redirect:" + back.build().encode().toUriString();
    }

    @PostMapping("/oauth2/token")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> token(@RequestParam Map<String, String> form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setCacheControl("no-store");       // RFC 6749 §5.1: a response with tokens must not be cached
        try {
            Map<String, Object> tokens = server.exchange(form.get("grant_type"), form.get("code"),
                    form.get("redirect_uri"), form.get("client_id"), form.get("code_verifier"));
            return new ResponseEntity<>(tokens, headers, HttpStatus.OK);
        } catch (AuthorizationServer.OAuthException ex) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", ex.error());
            body.put("error_description", ex.getMessage());
            return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
        }
    }

    @GetMapping("/oauth2/jwks")
    @ResponseBody
    public Map<String, Object> jwks() {
        return keys.jwks();
    }

    @GetMapping("/.well-known/openid-configuration")
    @ResponseBody
    public Map<String, Object> discovery() {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("issuer", settings.issuer());
        doc.put("authorization_endpoint", settings.issuer() + "/oauth2/authorize");
        doc.put("token_endpoint", settings.issuer() + "/oauth2/token");
        doc.put("jwks_uri", settings.issuer() + "/oauth2/jwks");
        doc.put("response_types_supported", List.of("code"));
        doc.put("grant_types_supported", List.of("authorization_code"));
        doc.put("code_challenge_methods_supported", List.of("S256"));
        doc.put("id_token_signing_alg_values_supported", List.of(TokenKeys.ALGORITHM));
        doc.put("scopes_supported", TokenSettings.KNOWN_SCOPES);
        doc.put("subject_types_supported", List.of("public"));
        return doc;
    }

    /** The one registered redirect URI of the workbench client, built from the address the browser used. */
    private static String callback(HttpServletRequest request) {
        return request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
                + request.getContextPath() + TokenSettings.CALLBACK_PATH;
    }
}
