// Lab 11, task C: the client side of the redirect. Runs on /tokens/callback.
'use strict';

const steps = document.getElementById('steps');
const log = text => { const li = document.createElement('li'); li.textContent = text; steps.append(li); };
const saved = JSON.parse(sessionStorage.getItem('lab11.flow') || 'null');
const query = new URLSearchParams(location.search);

async function exchange(code) {
    const response = await fetch('/oauth2/token', {
        method: 'POST', headers: { Accept: 'application/json' },
        body: new URLSearchParams({
            grant_type: 'authorization_code', code, client_id: saved.clientId,
            redirect_uri: saved.redirectUri, code_verifier: saved.verifier })
    });
    return { status: response.status, body: await response.json() };
}

(async () => {
    if (!saved) { log('No flow in progress in this browser tab: start it from the workbench.'); return; }
    saved.steps.push(`5. The authorization server redirected the browser back: ${location.pathname}?code=${(query.get('code') || '').slice(0, 6)}…&state=…`);
    if (query.get('error')) {
        saved.steps.push(`   the user refused: error=${query.get('error')}`);
    } else if (query.get('state') !== saved.state) {
        saved.steps.push('   state does NOT match the one sent: the response is rejected (possible CSRF / injected code)');
    } else {
        saved.steps.push('6. state matches the value stored before the redirect, so the response belongs to this request');
        const first = await exchange(query.get('code'));
        if (first.status === 200) {
            saved.steps.push('7. POST /oauth2/token with code + code_verifier → 200, tokens received');
            sessionStorage.setItem('lab11.tokens', JSON.stringify({
                access: first.body.access_token, id: first.body.id_token, scope: first.body.scope,
                expiresIn: first.body.expires_in }));
            const replay = await exchange(query.get('code'));
            saved.steps.push(`8. the same code sent again → ${replay.status} ${replay.body.error}: a code works once`);
            saved.verifierShown = saved.verifier.slice(0, 8) + '…';
        } else {
            saved.steps.push(`7. token endpoint → ${first.status} ${first.body.error}: ${first.body.error_description}`);
        }
    }
    delete saved.verifier;                         // the secret is not needed any more
    sessionStorage.setItem('lab11.flow', JSON.stringify(saved));
    saved.steps.forEach(log);
    history.replaceState(null, '', location.pathname);   // the code leaves the address bar and the history
})();
