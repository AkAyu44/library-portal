# Защита лабы 12: что открыть и что показать

Тема: тестирование Spring-приложения. Приложение задач (`kz.iitu.library.tasks`: `Task`, `TaskRepository`, `TaskService`, `TaskController`),
тесты лежат в `src/test/java/kz/iitu/library/tasks/`. Вариантов в методичке нет.

## Перед защитой

1. PostgreSQL: `C:\Users\kuatw\tools\pgsql\bin\pg_ctl -D C:\Users\kuatw\tools\pgdata start` (тесты идут в базе `springlab_test`, данные приложения не трогают).
2. Docker Desktop запущен (нужен только для теста Testcontainers).
3. IDEA: открыты `TaskService.java`, `TaskServiceTests.java`, `TaskServiceMockitoTests.java`, `TaskControllerWebMvcTests.java`, `TaskRepositoryDataJpaTests.java`,
   `TaskRestTestClientTests.java`, `TaskPostgresContainerTests.java`, отчёт JaCoCo `target\site\jacoco\index.html` (появляется после `.\mvnw clean test`).
4. Страница `http://localhost:8080/tasks` (запуск `java -jar target\library-portal-1.0.0.jar`, вход `user / user123`), чтобы показать приложение.

## По критериям методички (100 баллов)

| Критерий | Баллы | Что показать |
|---|---|---|
| Структура и функциональность | 10 | `/tasks`: создать, завершить, удалить, страница и сортировка. Статусы: 201 с Location, 404, 400, 204. Конструкторное внедрение, DTO, problem details |
| JUnit 5, осмысленные assertions | 20 | `TaskServiceTests`: `@BeforeEach` (сервис с фиксированным Clock), `assertEquals`, `assertNotNull`, `assertThrows`, параметризованный тест на пустой заголовок |
| Mockito | 15 | `TaskServiceMockitoTests`: `when(...).thenReturn`, `verify(repository).save(...)` с `ArgumentCaptor`, `findById`, `Optional.empty()` → `TaskNotFoundException`, `verify(never())` |
| `@WebMvcTest` / MockMvc | 15 | `TaskControllerWebMvcTests`: `@MockitoBean TaskService` (в Spring Boot 4 вместо `@MockBean`), GET список, GET по id, POST 201, пустой заголовок 400, 404 |
| `@DataJpaTest` | 10 | `TaskRepositoryDataJpaTests`: два сохранённых, сохранение заголовка и статуса, `findByCompleted`, `findByTitleContainingIgnoreCase`. Почему slice-тест: поднимается только JPA-часть, без контроллеров, сервисов и безопасности |
| Testcontainers | 15 | `TaskPostgresContainerTests`: `@Container @ServiceConnection PostgreSQLContainer("postgres:17-alpine")`, весь контекст, запись и чтение, порт контейнера не 5432. Запуск: `.\mvnw test -Dtest=TaskPostgresContainerTests` |
| JaCoCo + добавленные тесты | 10 | Было: `TaskService` 11 из 25 строк (44 %), 2 из 16 веток (12 %), `TaskController` 9 из 12 строк. Стало: 25 из 25, 16 из 16, 12 из 12. Список добавленных тестов в отчёте (таблица в разделе 10) |
| Качество кода и README | 5 | README: раздел «Lab 12: how to run the tests» |

Дополнительное задание (пагинация и сортировка): `GET /api/tasks?page=&size=&sort=&direction=&completed=`, `TaskPagingDataJpaTests` (границы страниц, порядок, пустой результат,
неверные параметры), `InvalidPageRequestException` из сервиса превращается контроллером в 400 (тест в `TaskControllerWebMvcTests`).

## Task 7 (RestTestClient): что сказать

В Spring Framework 7 (Boot 4.1) `RestTestClient` есть. Я использовал его двумя способами. `bindToController(...)`: контроллер в mock MVC окружении, без сокета и Tomcat
(read и create). `@SpringBootTest(RANDOM_PORT)` + `@AutoConfigureRestTestClient`: настоящий Tomcat на случайном порту, и анонимный GET `/api/tasks` получает 401 от настоящей цепочки безопасности.
Это не взаимозаменяемо с MockMvc: у MockMvc нет сервера вообще.

## Команды

```powershell
.\mvnw clean test                   # всё + отчёт JaCoCo в target\site\jacoco\index.html
.\mvnw test -Dgroups=unit           # unit
.\mvnw test -Dgroups=slice          # @WebMvcTest, @DataJpaTest, RestTestClient с mock MVC
.\mvnw test -Dgroups=integration    # весь контекст, настоящий сервер, Testcontainers
```

Всего 156 тестов, 0 падений, 0 пропущенных (прогон с запущенным Docker: `docs/lab12/out/raw_tests.log`). Без Docker Testcontainers-тест сам пропускается.
Лог отдельного запуска контейнерного теста: `docs/lab12/out/testcontainers.log` (PostgreSQL 17 в контейнере, порт 58813, 32 секунды, первый раз с загрузкой образа).

## Возможные вопросы

- **Пирамида тестов.** Много быстрых unit-тестов в основании, меньше интеграционных, мало E2E. Здесь: 20 unit, 24 slice, 5 integration (см. таблицу в разделе 12 отчёта).
- **Чем `@WebMvcTest` отличается от `@SpringBootTest`.** Поднимает только MVC (контроллеры, конвертеры, advice), всё остальное мок.
- **Почему не H2.** Миграции Flyway написаны под PostgreSQL, тест должен выполнять тот же SQL, что и продакшен.
- **Почему тест Testcontainers не зависит от моего PostgreSQL.** Контейнер на случайном порту, `@ServiceConnection` подменяет `spring.datasource.*`, тест проверяет, что URL содержит порт контейнера, а не `:5432/`.
- **Высокое покрытие значит хорошие тесты?** Нет: показывает только что код выполнился. Поэтому в добавленных тестах проверяются результаты (например, репозиторий не вызывается при неверной странице).

Артефакты: `docs/lab12/shots.py`, `build_report.py`, `out/coverage_*.csv`, `out/jacoco_initial`, `out/jacoco_final`, `out/raw_tests.log`.
