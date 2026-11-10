// Lab 10: the static pages (index.html, console.html) have no Thymeleaf and no sec: dialect,
// so they ask the server who is looking (GET api/lab10/me) and draw the same user chip as the templates.
'use strict';

(async () => {
    const nav = document.querySelector('.navbar');
    if (!nav) return;
    let me;
    try {
        const response = await fetch('api/lab10/me', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
        if (!response.ok) return;
        me = await response.json();
    } catch {
        return;
    }
    const link = (href, text, cls) => {
        const a = document.createElement('a');
        a.href = href;
        a.textContent = text;
        if (cls) a.className = cls;
        return a;
    };
    nav.append(link('security', 'Security'));
    if (me.authorities.includes('ROLE_ADMIN')) nav.append(link('admin', 'Administration'));
    if (!me.authenticated) {
        nav.append(link('login', 'Sign in', 'signin'));
        return;
    }
    const chip = document.createElement('span');
    chip.className = 'user-chip';
    const name = document.createElement('span');
    name.className = 'user-name';
    name.textContent = me.username;
    const roles = document.createElement('span');
    roles.className = 'user-roles';
    roles.textContent = `[${me.authorities.join(', ')}]`;
    // logout is a POST with the token, exactly like the form Thymeleaf renders on the other pages
    const form = document.createElement('form');
    form.method = 'post';
    form.action = 'logout';
    const token = document.createElement('input');
    token.type = 'hidden';
    token.name = me.csrf.parameterName;
    token.value = me.csrf.token;
    const button = document.createElement('button');
    button.type = 'submit';
    button.textContent = 'Sign out';
    form.append(token, button);
    chip.append(name, roles, form);
    nav.append(chip);
})();
