# Защита лабы 10: что открыть и что показать

## Перед защитой

1. PostgreSQL: `C:\Users\kuatw\tools\pgsql\bin\pg_ctl -D C:\Users\kuatw\tools\pgdata start`
   (если пишет `another server might be running`, база уже запущена).
2. Приложение: в IDEA ветка `lab10`, запуск `LibraryPortalApplication` или `.\mvnw spring-boot:run`.
3. Два окна браузера: обычное и приватное (Ctrl+Shift+N). В обычном войди как `admin / admin123`,
   в приватном как `user / user123`.
4. Клиент БД: в терминале
   `C:\Users\kuatw\tools\pgsql\bin\psql -U springlab -d springlab` (пароль `springlab`).
5. В IDEA открыты `security/SecurityConfiguration.java`, `security/DatabaseUserDetailsService.java`,
   `db/migration/V6__security.sql`, `service/BookService.java` (метод `delete`).

Почти всё показывается на странице `http://localhost:8080/security` (Security workbench).

## По чек-листу методички

| № | Что показать | Что сказать |
|---|---|---|
| 1 | В третьем окне (или после выхода) открыть `/books` | Аноним получает 302 на `/login`, а не 403 |
| 2 | `SecurityConfiguration.filterChain` | Правила читаются сверху вниз, первое совпадение решает. `denyAll()` последний, чтобы забытый URL был закрыт |
| 3 | Окно `user`: имя и кнопка Sign out в навбаре | Сессия работает, страница знает, кто смотрит (`sec:authentication`) |
| 4 | psql: `select username, password_hash from app_user;` | Хранится хеш, не пароль. `$2a$` версия BCrypt, `10` стоимость (2^10 раундов) |
| 5 | Строки `user` и `reader` (у обоих `user123`) | Хеши разные, потому что соль случайная и лежит внутри хеша |
| 6 | `DatabaseUserDetailsService` | Возвращает хеш и роли с префиксом `ROLE_`. In-memory менеджера больше нет |
| 7 | Окно `user`: открыть `/admin` | 403. Решение принял `AuthorizationFilter` по правилу `/admin/** → hasRole("ADMIN")` |
| 8 | Сравнить п. 1 и п. 7 | Оба отказа ловит `ExceptionTranslationFilter`. Аноним → entry point → `/login`; вошедший без роли → `AccessDeniedHandler` → 403 |
| 9 | Окно `user`, /security → «Call BookService.delete» | URL `/api/**` пускает USER, но `@PreAuthorize` на сервисе отказал. Без него USER удалил бы книгу через этот второй контроллер |
| 10 | Ctrl+U на `/books/new` (окно admin), найти `_csrf` | Поле вставил Thymeleaf через процессор Spring Security; настоящее значение лежит в HTTP-сессии |
| 11 | /security → «POST /books without the token», затем «with the token» | Без токена 403 от `CsrfFilter`: одной cookie мало, её браузер подставит и для чужого сайта |
| 12 | Вариант 7: выйти, войти как `user` с галочкой «Remember me», в DevTools → Application → Cookies удалить только `JSESSIONID`, обновить /security | В «Authentication» стоит `RememberMeAuthenticationToken`. Cookie `remember-me` HttpOnly на 14 дней, строка в `persistent_logins`, токен меняется при каждом автовходе |

Матрица доступа (п. 3.4): на /security нажать «Run for this session» в каждом окне,
и для анонима тоже. Результаты складываются в три колонки.

Тесты: правый клик по `Lab10SecurityTests.java` → Run, 10 зелёных. Всего `.\mvnw test` даёт 65.

Повторить все проверки curl-ом одной командой (Git Bash): `bash docs/lab10/probe.sh`,
результаты в `docs/lab10/out/*.txt`.

## Если что-то пошло не так

- `Port 8080 already in use`: старый экземпляр ещё работает, просто открой ссылки или останови его.
- Не пускает `reader`: его могли выключить на `/admin`, нажми Enable.
- После входа открылась страница с 403: браузер вернул на сохранённый запрос, на который у пользователя нет прав. Открой `/security` вручную.
