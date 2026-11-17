# Защита лабы 9: что открыть, что нажать, что сказать

Перед защитой: PostgreSQL запущен, приложение запущено (`.\mvnw spring-boot:run`), открыт браузер.

## 0. Вступление (30 секунд)
Скажи: «Лаба 9 сделана в том же проекте Library Portal, ветка lab09. База PostgreSQL, миграции через Flyway.
Все задания можно запустить кнопками на странице /transactions.»

Открой `http://localhost:8080/` и покажи карточки Lab 9 и три кнопки сверху (Workbench, API console, Swagger).

## 1. Миграции (задание E): начни с них
1. В IDEA открой `src/main/resources/db/migration`: V1 и V2 как в методичке, V3 каталог из лабы 8, V4 аудит, V5 индекс.
2. В `application.yml` покажи `ddl-auto: validate`. Скажи: «таблицы создаёт Flyway, Hibernate только проверяет».
3. На `/transactions` внизу таблица **flyway_schema_history**: 5 миграций, контрольные суммы, все ✓.
4. Покажи в логе запуска строку `Schema "public" is up to date. No migration necessary.`: при перезапуске ничего не выполняется повторно.
5. Скажи, почему нельзя менять применённую миграцию: Flyway хранит checksum, при изменении приложение не стартует
   (в отчёте рисунок с «Migration checksum mismatch»). Изменение схемы всегда оформляется новой версией, как V5.

## 2. Задание A: транзакция и откат (`/transactions`, блок «Transfer & rollback»)
Сначала нажми **Reset balances** (Alice 1000, Bob 500).

| Что выбрать | Что увидишь | Что сказать |
|---|---|---|
| NORMAL, 100 | Alice 900, Bob 600, COMMITTED | обе записи в одной транзакции |
| NORMAL, 5000 | ROLLED BACK, ничего не изменилось | нехватка денег, RuntimeException |
| FAIL_AFTER_DEBIT, 100 | ROLLED BACK | UPDATE ушёл в базу, но откатился |
| CHECKED_EXCEPTION, 100 | жёлтое PARTIAL COMMIT, 100 пропало | checked-исключение по умолчанию коммитит |
| CHECKED_WITH_ROLLBACK_FOR, 100 | ROLLED BACK | `rollbackFor` добавляет checked в правила отката |

Код: `service/TransferService.java`.

## 3. Задание B: propagation
Нажми **Inner REQUIRED**: «Audit row ROLLED BACK». Потом **Inner REQUIRES_NEW**: «Audit row KEPT»,
строка появилась в таблице Audit rows внизу.
Скажи: «REQUIRED присоединяется к внешней транзакции и откатывается с ней. REQUIRES_NEW приостанавливает внешнюю,
открывает свою и коммитит её до того, как внешняя упала». Код: `service/TransferAuditService.java`. Это отдельный бин,
потому что @Transactional работает через прокси.
Дополнительно: кнопка **MANDATORY without a transaction** даёт ошибку IllegalTransactionStateException.

## 4. Задание C: isolation
Нажми **READ_COMMITTED**: второе чтение 150.00, это non-repeatable read.
Нажми **REPEATABLE_READ**: второе чтение 100.00, а UPDATE падает с «could not serialize access».
Скажи: «база PostgreSQL 16, уровень проверен запросом show transaction_isolation. В REPEATABLE READ PostgreSQL держит
снимок данных. В MySQL или H2 поведение другое». Код: `transaction/IsolationLab.java`.

## 5. Задание D: optimistic locking
Нажми **Run the conflict**: вторая копия с version 0 не записывается, в шагах видно
`update accounts ... where id=? and version=?`, в базе осталось 110.00 version 1, после повтора 130.00 version 2.

Живая демонстрация: открой `/transactions` в двух вкладках. Во вкладке 1 переименуй Alice и нажми Save.
Во вкладке 2 переименуй Alice по-другому и нажми Save: появится жёлтое CONFLICT, ничего не перезаписано.
Скажи: «@Version добавляет версию в WHERE. Если изменено 0 строк, значит кто-то уже записал раньше. Без этого был бы lost update».

## 6. API-консоль (если спросят про REST)
`http://localhost:8080/console.html` → Lab 9 → «Task D: stale version → 409» → Send PUT → 409 Conflict.

## 7. Тесты
В IDEA: правой кнопкой по `src/test/java/kz/iitu/library/Lab9TransactionTests.java` → Run, 14 зелёных.
Или в терминале: `.\mvnw test`, 55 тестов, 0 ошибок.

## Короткие ответы на вопросы
- **@Transactional**: прокси открывает транзакцию до метода, коммитит после, откатывает при RuntimeException. Границу ставят на метод сервиса, то есть на одну бизнес-операцию.
- **REQUIRED и REQUIRES_NEW**: общая транзакция с вызывающим методом или отдельная, независимая.
- **READ_COMMITTED** убирает dirty read, **REPEATABLE_READ** ещё и non-repeatable read. Поведение зависит от базы.
- **@Version**: версия попадает в WHERE при UPDATE; 0 строк означает OptimisticLockException.
- **Миграции неизменяемы**, иначе базы разных сред разойдутся. Flyway ловит изменение по checksum.
- **Flyway или Liquibase**: Flyway — простой SQL для одной базы. Liquibase — YAML/XML под много баз, rollback, preconditions.
