# Защита лабы 13: что открыть и что показать

Вариант 7: `ReviewService.forBook` + Caffeine · @Async: проверка отзыва (модерация) · @Scheduled: еженедельный дайджест, cron пн 09:00 ·
нагрузка: задержка 300 мс, пул Tomcat 25, concurrency 200. Лектор: Yestay Mergengali. Защита 50 баллов, нужно минимум 20.

## Что должно быть готово (методичка: «обе программы готовы к запуску»)

1. PostgreSQL: `C:\Users\kuatw\tools\pgsql\bin\pg_ctl -D C:\Users\kuatw\tools\pgdata start` (если пишет `another server might be running`, он уже работает).
2. Сборка один раз: `.\mvnw -DskipTests package` и `reactive-demo\mvnw -DskipTests package` (из папки reactive-demo).
3. Каталог (порт 8080) для показа кэша, @Async и @Scheduled, расписание ускорено до 10 секунд:
   `java -jar target\library-portal-1.0.0.jar --app.reviews.digest-cron="*/10 * * * * *"`
   Зайти на `http://localhost:8080/reviews` под `user / user123`.
4. Для замеров приложение запускать так: `java -jar target\library-portal-1.0.0.jar --spring.profiles.active=perf`
   (и `--spring.profiles.active=perf,vt` для виртуальных потоков). Профиль `perf` включает `/api/slow` и пул Tomcat 25.
5. reactive-demo (порт 8081): `java -jar reactive-demo\target\reactive-demo-1.0.0.jar`.
6. oha лежит в `C:\Users\kuatw\tools\oha\oha-windows-amd64.exe` (версия 1.17.0, скачана с официального релиза hatoo/oha).
7. Открыт файл `docs/lab13-evidence.md` (таблица, потолок, пояснения).

## Чек-лист методички (50 баллов)

| № | Что показать | Баллы | Как показать и что сказать |
|---|---|---|---|
| 1 | Ветка `lab13`, запускаются каталог и reactive-demo | 2 | `git branch`, запустить оба jar (пункты 3 и 5 выше) |
| 2 | Второй одинаковый read без SQL в логе | 5 | `/reviews` → «Read the reviews of the book» дважды: первый «1 SQL statement(s) · database», второй «0 SQL · cache». В консоли с приложением виден `select ... from reviews` только у первого |
| 3 | Update вытесняет кэш, следующий read снова с SQL | 4 | Кнопка «POST (evicts…)» (или `PUT /api/reviews/{id}` в API console), потом read: снова 1 SQL. Ещё вытесняют delete и итог модерации |
| 4 | Кэш снаружи | 3 | Кнопка `GET /api/lab13/cache` (ключи, hits/misses, тип значения `BookReviews`) и `GET /actuator/caches` под `admin / admin123` |
| 5 | @Async: ответ за миллисекунды, в логе два имени потока | 5 | Поле Mode = async, «POST…moderate»: 202 за ~8 мс. В логе `moderating review N on async-3`, запрос пришёл на `http-nio-8080-exec-N`. Для curl: `curl -w "%{time_total}\n" ...` как в `docs/lab13/out/task2_async.txt` |
| 6 | Self-invocation показать живьём и объяснить | 3 | Mode = self: те же 2 секунды, в ответе `ranOn` = `requestThread`. Причина: `this.check()` идёт мимо прокси Spring, а @Async работает через прокси. Исправление: вызывать из другого бина (так и сделано в `ReviewService`) |
| 7 | @Scheduled на потоке `sched-` по расписанию | 3 | В консоли каталога раз в 10 секунд `weekly digest: ... (thread sched-1)`. Кнопка `GET /api/lab13/scheduler`: cron, зона `Asia/Almaty`, `nextFire`. Настоящий cron `0 0 9 * * MON` с зоной в аннотации `DigestJob` |
| 8 | Таблица platform vs virtual: concurrency, p50, p99 | 6 | `docs/lab13-evidence.md`. Мои цифры: 82.5 req/s (p50 2721, p99 3648) против 595 req/s (p50 303, p99 832), concurrency 200 |
| 9 | Расчётный потолок и насколько близко измерение | 4 | 25 / 0.3 = 83.3 req/s, измерено 82.5 (99 %). Закон Литтла: пропускная способность ≤ потоки / время удержания потока |
| 10 | WebFlux обслуживает Reactor Netty, тем же oha | 5 | Запустить reactive-demo, `curl localhost:8081/slow` → `"thread":"parallel-N"`; `/blocking` → `reactor-http-nio-N`. Замер: `oha -n 2000 -c 200 --no-tui http://localhost:8081/slow` |
| 11 | /blocking рушится, boundedElastic возвращает часть | 5 | 39.7 req/s (12 потоков event loop / 0.3 = 40), потом `/fixed`: 331 req/s. Только часть: boundedElastic тоже пул, потолок 10×12 = 120 потоков, 120 / 0.3 = 400 req/s, а запросов 200 |
| 12 | Что выбрал бы для каталога и почему | 5 | Виртуальные потоки: каталог на JPA/Thymeleaf/Spring Security блокирующий, одна настройка дала 82→595 req/s, ничего переписывать не надо |

## Команды замера (если лектор просит повторить)

```powershell
# платформенные потоки: приложение запущено с профилем perf
C:\Users\kuatw\tools\oha\oha-windows-amd64.exe -n 500  -c 50  --no-tui http://localhost:8080/api/slow   # прогрев, цифры выбросить
C:\Users\kuatw\tools\oha\oha-windows-amd64.exe -n 2000 -c 200 --no-tui http://localhost:8080/api/slow   # замер
```

Затем перезапустить с `--spring.profiles.active=perf,vt`, снова прогрев и замер той же командой. Скрипт делает всё сам: `bash docs/lab13/perf.sh`
(он сам запускает и останавливает серверы; если порты 8080/8081 заняты, остановится, ничего не убивая).
Цифры на другом запуске будут чуть другие, это нормально. Правило лабы: рядом с числом всегда писать concurrency.

## Вопросы лектора и ответы

1. **Caffeine, два экземпляра. Библиотекарь исправил название на A. Что вернёт B?** Старое значение, пока запись не истечёт
   (`expireAfterWrite=10m`, то есть до 10 минут) или B сам её не вытеснит. Что менять: общий кэш (Redis) или короче время жизни.
2. **Почему @Async принимает id, а не сущность?** Метод идёт на другом потоке и вне транзакции вызывающего: сущность отсоединена,
   ленивые поля упадут, объект становится общим для двух потоков. По id метод заново читает свежее состояние в своей транзакции.
3. **queue-capacity 50, max-size 8, пришло 55 задач.** Первые 4 идут на core-потоки, следующие 50 в очередь, 55-я создаёт 5-й поток
   (очередь полна). Работают 5 потоков, 50 ждут, 0 отклонено (кнопка «Submit 55 slow tasks»: `poolSizeNow 5, queuedNow 50, rejected 0`).
   При 60 задачах: 8 потоков, 50 в очереди, 2 отклонены (`TaskRejectedException`).
4. **Потолок и почему измерение ниже.** 83.3, измерено 82.5. Ниже, потому что потолок предполагает, что каждый поток занят каждое мгновение.
5. **Что ограничивает пропускную способность с виртуальными потоками? А если /api/slow ходит в PostgreSQL?** Сейчас: 200 одновременных запросов
   генератора (200 / 0.3 = 667). С запросом в БД: пул соединений Hikari (по умолчанию 10) и сама база. Виртуальные потоки делают ожидание дешёвым, но не увеличивают пул соединений.
6. **Обвал /blocking в цифрах.** 12 потоков event loop (по числу логических процессоров, я посчитал `reactor-http-nio-1..12`), каждый занят 300 мс: 12 / 0.3 = 40 req/s.
7. **Почему boundedElastic вернул только часть?** Это тоже пул: максимум 10 потоков на процессор = 120, потолок 400 req/s, а 200 запросов не помещаются, часть ждёт поток (p50 599 мс).
8. **Перевёл бы каталог на WebFlux?** За: много параллельных медленных внешних вызовов. Против: JPA/JDBC блокирующие, придётся каждый вызов уводить на boundedElastic;
   вся остальная часть (Thymeleaf, MVC, Spring Security из лаб 10–11) написана под блокирующий код, это переписывание приложения.

## Типичные ловушки из методички

- Каждый read пишет SQL: нет @EnableCaching (он в `reviews/CacheConfig`) или вызов метода из того же класса.
- @Async отвечает 2 секунды: self-invocation (специально показано) или нет @EnableAsync (в `reviews/AsyncConfig`).
- Виртуальные потоки ничего не меняют: профиль `vt` не включён или приложение не перезапущено. Проверить поле `thread` в ответе (`VirtualThread[...]`).
- reactive-demo стартует на Tomcat: в его classpath оказался `spring-boot-starter-web`. Там только `spring-boot-starter-webflux`.
- `/api/slow` не должен быть публичным в итоговом коде: он существует только в профиле `perf` (`perf/SlowController`, `perf/PerfSecurity`),
  тест `Lab13ApiTests` проверяет 401/404 без профиля.

## Тесты

`.\mvnw clean test` даёт 180 тестов (с запущенным Docker ни один не пропущен; без Docker пропускается один Testcontainers-тест из лабы 12).
Известное ограничение кэша (может спросить лектор): чтение, начатое до коммита модерации, может положить старое значение в кэш уже после вытеснения;
запись живёт до истечения (10 минут). Лечится коротким временем жизни или версией в записи кэша. Тесты лабы 13: `Lab13CacheTests`, `Lab13AsyncTests`, `Lab13ExecutorTests`,
`Lab13SchedulingTests`, `Lab13ApiTests`. Артефакты: `probe.sh` (кэш, @Async, @Scheduled → `docs/lab13/out/*.txt`), `perf.sh` (замеры), `shots.py`, `evidence.py`, `build_report.py`.
