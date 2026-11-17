package kz.iitu.library.token;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Lab 11: the token workbench page and the redirect target (callback) of the OAuth flow. */
@Controller
public class TokensPageController {

    private final TokenSettings settings;

    public TokensPageController(TokenSettings settings) {
        this.settings = settings;
    }

    @GetMapping("/tokens")
    public String workbench(Model model) {
        model.addAttribute("issuer", settings.issuer());
        model.addAttribute("audience", settings.audience());
        model.addAttribute("clientId", TokenSettings.CLIENT_ID);
        return "tokens/workbench";
    }

    /** The authorization server redirects here with ?code=…&state=…; the page's script finishes the flow. */
    @GetMapping(TokenSettings.CALLBACK_PATH)
    public String callback(Model model) {
        model.addAttribute("clientId", TokenSettings.CLIENT_ID);
        return "tokens/callback";
    }
}
