# Защита лабы 11: что открыть и что показать

## Перед защитой

1. PostgreSQL: `C:\Users\kuatw\tools\pgsql\bin\pg_ctl -D C:\Users\kuatw\tools\pgdata start`
   (если пишет `another server might be running`, база уже запущена).
2. Приложение: ветка `lab11`, `.\mvnw spring-boot:run` или запуск `LibraryPortalApplication` в IDEA.
3. Браузер: `http://localhost:8080/tokens`, войти как `user / user123` (в токенах это Alex).
4. В IDEA открыты `token/TokenValidator.java`, `token/AuthorizationServer.java`, `token/InvoiceAccess.java`.

Всё показывается на странице `/tokens`. Ключи подписи живут в памяти: после перезапуска приложения старые токены
перестают проходить, это нормально.

## По заданиям методички

| Задание | Что показать | Что сказать |
|---|---|---|
| A | /tokens → «Handout sample» | Три части: header, payload, signature. iss, sub, aud, scope читаются без ключа. Роль `roles`, атрибут `department` |
| A | Таблица проверок под образцом | Образец не принять: подписи нет, ключа `training-key-01` нет, issuer и audience чужие, `exp` в прошлом, `typ` не `at+jwt` |
| B | «Run the 6 scenarios» | Шесть токенов с одним дефектом каждый, все отклонены тем же валидатором, что защищает API |
| B | «Mint a tampered token» (после входа) | Подпись не сходится, хотя токен прекрасно декодируется. Base64URL не защита, а кодировка |
| C | Упражнение «Order the events», «Check my order» | Правильный порядок для напечатанных пунктов: 5, 3, 1, 6, 2, 4 |
| C | «Start the flow»: логин, Allow | Реальный code flow с PKCE S256. Страница callback показывает проверку `state`, обмен кода и отказ на повторное использование кода |
| C | Таблица «Access token / ID Token» | Разные `typ` и `aud`. ID Token читает клиент, API его не принимает |
| C | `http://localhost:8080/oauth2/authorize?response_type=code&client_id=workbench&redirect_uri=http://evil.example/cb&scope=openid&state=x` | Чужой `redirect_uri`: ошибка на странице сервера, редиректа нет (иначе open redirect) |
| D | Таблица RBAC и форма «Ask the policy» | Alex read — ALLOW, Alex update — DENY, Sam reports:read — ALLOW, Riley users:manage — ALLOW. Плюс: просто. Минус: нет контекста |
| E | Таблица ABAC | 1 ALLOW, 2 DENY (department), 3 DENY (classification), 4 DENY (device_managed). Расширение: галочка time window, час 3 → DENY, политика v2 |
| F | Блок «Secure API», «Send request» | 10 проверок по порядку. 401 — не знаю кто ты, 403 — знаю и нет |
| F | Снять «managed», выбрать INV-1004 | Токен и RBAC прошли, ABAC отказал по устройству |
| F | «Run them» | 10 негативных случаев, у каждого ожидаемый статус совпал с фактическим |
| F | Audit log | subject, действие, ресурс, решение, версия политики, `jti`. Самого токена нет |

Тесты: правый клик по `Lab11TokenTests.java` → Run, 42 зелёных. Всего `.\mvnw test` даёт 107.

Повторить проверки curl-ом (Git Bash): `bash docs/lab11/probe.sh`, результаты в `docs/lab11/out/`.
Пересобрать картинки: `python docs/lab11/shots.py` и `python docs/lab11/diagram.py`, отчёт: `python docs/lab11/build_report.py`.

## Возможные вопросы

- Почему не библиотека для JWT? Чтобы были видны три части и каждая проверка. В продакшене берут resource server из Spring Security (Nimbus).
- Почему `alg` решает сервер? Иначе `alg: none` или HMAC с открытым ключом как секретом проходят проверку.
- Чем 401 отличается от 403? 401: токен плохой или его нет. 403: токен хороший, прав нет.
- Откуда `device_managed`? В жизни из сервиса состояния устройства. Здесь заголовок `X-Device-Managed`, не токен, потому что токеном владеет пользователь.
- Почему `/oauth2/token` без CSRF? У него нет cookie сессии, его защита — одноразовый код и PKCE verifier.

## Если что-то пошло не так

- `Port 8080 already in use`: старый экземпляр ещё работает, просто открой ссылки.
- «Mint …» и «Start the flow» не видны: нужно войти, анониму доступны только разбор образца, чеклист, RBAC и ABAC.
- Токен из прошлого запуска не проходит: приложение перезапускалось, ключ новый. Выпусти токен заново.
