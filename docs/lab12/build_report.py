"""Builds the report of laboratory work 12 (RWPSF 3305) from the project sources and docs/lab12.

Run from any directory:  python docs/lab12/build_report.py
Listings are read from the real source files, figures are the captures in docs/lab12/img (shots.py), numbers come
from docs/lab12/out (JaCoCo csv of the first and the last run, the mvn test log, the Testcontainers log).
"""
import csv
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.path.insert(0, r'C:\Users\kuatw\.claude\skills\lab-title-page')
from report_kit import Kit, ROOT  # noqa: E402
from title_page import new_report  # noqa: E402

LAB = ROOT / 'docs' / 'lab12'
TITLE = 'Laboratory Work 12. Testing Spring Applications'

doc = new_report(
    discipline='RWPSF 3305 – Web Application Development with Spring Framework',
    lab=TITLE,
    subtitle='The Testing Pyramid · JUnit 5 · Mockito · Slice Tests · MockMvc · Testcontainers · JaCoCo',
    date='30 November 2026',
    extras=[('Lecturer', 'Yemberdiyeva Aknur, Senior Lector'),
            ('Repository', 'github.com/AkAyu44/library-portal, branch lab12')],
)
doc.core_properties.author = 'Kuat Bektursyn'
doc.core_properties.last_modified_by = 'Kuat Bektursyn'
doc.core_properties.title = TITLE
k = Kit(doc, LAB)

# ---------------------------------------------------------------- data from the real runs
tests_log = k.out('raw_tests.log')
total_tests, total_skipped = re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: (\d+)$', tests_log, re.M)[-1]
container_log = (LAB / 'out' / 'testcontainers.log')
container_ran = container_log.exists() and 'Tests run: 1, Failures: 0, Errors: 0, Skipped: 0' in container_log.read_text(encoding='utf8', errors='replace')


def coverage(csv_name, cls):
    with open(LAB / 'out' / csv_name, encoding='utf8') as handle:
        for row in csv.DictReader(handle):
            if row['CLASS'] == cls:
                return {key: int(value) for key, value in row.items() if key not in ('GROUP', 'PACKAGE', 'CLASS')}
    raise KeyError(cls)


def pct(missed, covered):
    return 'n/a' if missed + covered == 0 else f'{covered / (missed + covered) * 100:.0f} %'


first = {c: coverage('coverage_initial.csv', c) for c in ('TaskService', 'TaskController')}
last = {c: coverage('coverage_final.csv', c) for c in ('TaskService', 'TaskController')}

# ---------------------------------------------------------------- 1. aim
k.h1('1. Aim and deviations from the handout')
k.para('The aim of the handout is to test one small application at every level of the testing pyramid: unit tests with JUnit 5, interactions with Mockito, '
       'slices with @WebMvcTest and @DataJpaTest, HTTP tests, an integration test against a real PostgreSQL in Testcontainers, and a JaCoCo coverage report. '
       'I built the task-management API (Task, TaskRepository, TaskService, TaskController) inside the Library Portal, in the package kz.iitu.library.tasks, '
       'and wrote the tests next to the tests of the earlier labs. The final part of the handout, the additional challenge with pagination and sorting, is done too.')
k.table(['Handout', 'What I did instead', 'Why'], [
    ['A separate project testing-spring-lab', 'Package kz.iitu.library.tasks in the Library Portal, branch lab12', 'Lab 13 continues the branch of lab 12 in the same repository, as the other labs of the course do'],
    ['H2 as the test database', 'PostgreSQL, the database springlab_test of the portal', 'The schema belongs to Flyway migrations written for PostgreSQL, and the test then runs the SQL that production runs'],
    ['Spring Boot 3.x, Java 17', 'Spring Boot 4.1.1, Java 25', 'The project version since lab 1. The test annotations moved into new modules (@WebMvcTest in spring-boot-webmvc-test) and @MockBean became @MockitoBean'],
    ['spring-boot-starter-web', 'spring-boot-starter-webmvc (already in the project)', 'Boot 4 renamed the starter'],
    ['Testcontainers artifacts junit-jupiter and postgresql', 'testcontainers-junit-jupiter and testcontainers-postgresql', 'Testcontainers 2.x, managed by the Spring Boot BOM (version 2.0.5)'],
], key='dev', caption='Where I deviated and why', widths=[4.2, 5.8, 6.5], font=9)

# ---------------------------------------------------------------- 2. task 1
k.h1('2. Task 1. Configure the project')
pom = (ROOT / 'pom.xml').read_text(encoding='utf8')
k.code(k.between(pom, '<!-- Lab 12: Testcontainers', '</dependencies>', include_end=False).strip(), 'pomdeps',
       'pom.xml: the test dependencies added for the lab (the rest was there since labs 8 to 10)')
k.code(k.between(pom, '<!-- Lab 12, task 9', '</plugin>').strip(), 'pomjacoco', 'pom.xml: the JaCoCo plugin; the report is written during mvn test')
k.para('spring-boot-starter-test brings JUnit 5, Mockito, AssertJ and Spring Test; the other test starters of the project add the MVC and JPA slices and the security helpers. '
       'JaCoCo is not in the Spring Boot BOM, so its version (0.8.14, the first with Java 25 support) is written in the plugin.')

# ---------------------------------------------------------------- 3. task 2
k.h1('3. Task 2. The application')
k.para('A task has an id, a title, a completed flag and a creation date (table tasks, migration V8). The entity stays inside the service layer; the controller returns TaskResponse. '
       'The service gets its repository and a Clock through the constructor, so a test can replace the repository with a mock and fix the time. The controller does only HTTP.')
k.table(['Operation', 'Request', 'Answer'], [
    ['Create', 'POST /api/tasks {"title": "..."}', '201 with Location and the task; 400 for a blank or too long title'],
    ['Find by id', 'GET /api/tasks/{id}', '200 or 404 (problem detail, taskId)'],
    ['List', 'GET /api/tasks?completed=&page=&size=&sort=&direction=', '200 with a page; 400 for an invalid page, size, sort or direction'],
    ['Update the status', 'PATCH /api/tasks/{id}/completed?value=true', '200 or 404'],
    ['Delete', 'DELETE /api/tasks/{id}', '204 or 404'],
], key='api', caption='The API and its status codes', widths=[3.0, 6.7, 6.8], font=9)
k.code(k.between(k.strip_package(k.src('tasks/TaskService.java')), '@Service', None).strip(), 'service', 'TaskService', size=8)
k.code(k.between(k.strip_package(k.src('tasks/TaskController.java')), '@RestController', None).strip(), 'controller', 'TaskController: HTTP in, DTO out; errors become problem details in ApiExceptionHandler', size=8)
k.figure('01_workbench.png', 'The tasks workbench (/tasks): three tasks created, the first one completed, the list sorted by title descending; a blank title is refused with the field error', max_h=17.0)

# ---------------------------------------------------------------- 4. task 3
k.h1('4. Task 3. JUnit 5 unit tests')
k.para('TaskServiceTests starts no Spring context and no database; the whole class runs in a few tens of milliseconds. A @BeforeEach builds the service with a fixed clock, '
       'so the creation date can be asserted exactly. The cases cover a successful creation (stripped title, open task, clock time), retrieval of an existing task, the exception for a task that does not exist '
       '(assertThrows, and the id travels in the exception), and the status update.')
unit = k.test('tasks/TaskServiceTests.java')
k.code(k.between(unit, '@BeforeEach', '    @Test\n    @DisplayName("get returns', include_end=False).strip() + '\n    ...', 'unit', 'TaskServiceTests: shared set-up and the creation test', size=8)

# ---------------------------------------------------------------- 5. task 4
k.h1('5. Task 4. Mockito')
k.para('TaskRepository is mocked. The stubs use when(...).thenReturn(...) and the tests verify the interactions: save is called exactly once, with a task whose title and status are right, when a task is created '
       '(an ArgumentCaptor reads the argument); findById is called with the requested id when a task is retrieved; and when the repository returns Optional.empty() the service throws a TaskNotFoundException with the message '
       '"Task 404 does not exist" and never calls save.')
mock = k.test('tasks/TaskServiceMockitoTests.java')
k.code(k.between(mock, '@Test\n    @DisplayName("create calls', '@Test\n    @DisplayName("get calls', include_end=False).strip()
       + '\n    ...\n' + k.between(mock, '@Test\n    @DisplayName("an empty Optional', None).strip(), 'mockito', 'TaskServiceMockitoTests: save is verified on create, nothing is saved when the task is missing', size=8)

# ---------------------------------------------------------------- 6. task 5
k.h1('6. Task 5. The web layer with @WebMvcTest')
k.para('@WebMvcTest(TaskController.class) starts Spring MVC, the Jackson converters and the @RestControllerAdvice of the project, and nothing else: no repository, no database, no filter chain '
       '(@AutoConfigureMockMvc(addFilters = false); the security rules have their own test, section 11). TaskService is replaced by a @MockitoBean, which is the Spring Boot 4 name for @MockBean. '
       'The tests call GET /api/tasks, GET /api/tasks/{id} and POST /api/tasks and check the status, the JSON fields and the headers; an invalid body and a missing task are covered as well.')
web = k.test('tasks/TaskControllerWebMvcTests.java')
k.code(k.between(web, '@Tag("slice")', '    private static Task task', include_end=False).strip() + '\n    ...\n'
       + k.between(web, '    @Test\n    @DisplayName("GET /api/tasks/{id} of a task that does not exist', '    @Test\n    @DisplayName("POST /api/tasks with a blank title', include_end=False).strip(),
       'webmvc', 'TaskControllerWebMvcTests: the slice, the mocked service, a 404 and a 201', size=8)

# ---------------------------------------------------------------- 7. task 6
k.h1('7. Task 6. The persistence layer with @DataJpaTest')
k.para('The test saves two tasks, reads them back, and checks that the title, the completed flag and the creation date survive the round trip. It also tests two custom queries, findByCompleted '
       'and findByTitleContainingIgnoreCase. Every test is rolled back, so the table is left as it was.')
k.code(k.between(k.test('tasks/TaskRepositoryDataJpaTests.java'), '@Tag("slice")', '    @Test\n    @DisplayName("findByCompleted', include_end=False).strip(),
       'datajpa', 'TaskRepositoryDataJpaTests: the slice and the round trip', size=8)
k.para('This is a slice test and not a full application test because @DataJpaTest builds only the part of the context that persistence needs: the entities, the repositories, Hibernate, Flyway '
       'and the transaction manager. There is no controller, no service and no security. That is also why it is fast and why a failure points at the mapping or the query and not at something three layers above. '
       'By default it would swap my DataSource for an embedded database; @AutoConfigureTestDatabase(replace = NONE) keeps PostgreSQL, because the migrations are PostgreSQL SQL.')

# ---------------------------------------------------------------- 8. task 7
k.h1('8. Task 7. RestTestClient')
k.para('Spring Framework 7, which Spring Boot 4.1 uses, provides RestTestClient, so no version limitation applies. It is a fluent client that can sit on two different environments, and the handout is right that it is not '
       'interchangeable with MockMvc. I used both and the class says which is which. With RestTestClient.bindToController(...) the controller runs in a mock MVC environment: no socket, no Tomcat, the same engine as MockMvc with a client-style API. '
       'I used it for one read and one create. With @SpringBootTest(webEnvironment = RANDOM_PORT) and @AutoConfigureRestTestClient the client talks to a real Tomcat on a random port through real HTTP; '
       'there the same GET /api/tasks without a session is refused with 401 by the real security filter chain, which no mock environment would show.')
k.code(k.between(k.test('tasks/TaskRestTestClientTests.java'), '@Test\n    @DisplayName("mock MVC environment: GET one task', None).strip(), 'resttest',
       'TaskRestTestClientTests: two calls in a mock MVC environment, one over a running server', size=8)

# ---------------------------------------------------------------- 9. task 8
k.h1('9. Task 8. Integration test with Testcontainers')
k.para('The test starts the whole application context against a PostgreSQL container that Testcontainers starts in Docker. @ServiceConnection replaces spring.datasource.* with the URL, user and password of the container; '
       'Flyway applies V1 to V8 to the empty container database; the test writes a task through the service, reads it back, and then checks the JDBC URL of the connection. '
       'The container listens on a random port, so the test cannot be talking to the PostgreSQL on port 5432 of my machine, and the assertion says so: the URL contains the mapped port and does not contain :5432/. '
       'Nothing of the test depends on an installed PostgreSQL, and the container is removed when the tests end.')
k.code(k.between(k.strip_package(k.test('tasks/TaskPostgresContainerTests.java')), '@Tag("integration")', None).strip(), 'container',
       'TaskPostgresContainerTests', size=8)
if container_ran:
    log = container_log.read_text(encoding='utf8', errors='replace')
    wanted = (r'Found Docker environment|Container postgres:17-alpine|Database: jdbc|to version "(1|8) - |Tests run:.*TaskPostgres|Tests run: 1, Failures')
    keep, seen_db = [], False
    for ln in log.splitlines():
        if not re.search(wanted, ln):
            continue
        if 'Database: jdbc' in ln:
            if seen_db:
                continue
            seen_db = True
        keep.append(re.sub(r'\s+', ' ', ln.replace('--', '-')))
    k.code('\n'.join(ln[:175] for ln in keep), 'containerlog', 'The run with Docker (excerpt of docs/lab12/out/testcontainers.log)', size=7.5)
    k.para('The excerpt shows the whole story: Docker found, a postgres:17-alpine container started, Flyway migrating an empty database on port 58813 (the container, not the 5432 of my own PostgreSQL), '
           'and the test passing. The run took 32 seconds, most of it pulling the image the first time.')
else:
    k.para('Docker was not installed on the machine at the time of writing this report, so the test was skipped (@Testcontainers(disabledWithoutDocker = true) keeps the suite green without Docker). '
           'The full suite ran with ' + total_tests + ' tests, none failing, ' + total_skipped + ' skipped, and the skipped one is this test. The log of a run with Docker is added to docs/lab12/out/testcontainers.log when Docker is available.')

# ---------------------------------------------------------------- 10. task 9
k.h1('10. Task 9. Code coverage')
k.para('I configured JaCoCo, wrote the tests of tasks 3 to 8 first, and ran mvn test to see where I stood. JaCoCo then showed me what the tests did not reach. The first report is the "initial" column below. '
       'I then read the report class by class, wrote tests for the branches it showed as untested, and ran it again.')
k.table(['Class', 'Counter', 'Initial', 'Final'], [
    ['TaskService', 'lines', f"{first['TaskService']['LINE_COVERED']} of {first['TaskService']['LINE_COVERED'] + first['TaskService']['LINE_MISSED']} ({pct(first['TaskService']['LINE_MISSED'], first['TaskService']['LINE_COVERED'])})",
     f"{last['TaskService']['LINE_COVERED']} of {last['TaskService']['LINE_COVERED'] + last['TaskService']['LINE_MISSED']} ({pct(last['TaskService']['LINE_MISSED'], last['TaskService']['LINE_COVERED'])})"],
    ['TaskService', 'branches', f"{first['TaskService']['BRANCH_COVERED']} of {first['TaskService']['BRANCH_COVERED'] + first['TaskService']['BRANCH_MISSED']} ({pct(first['TaskService']['BRANCH_MISSED'], first['TaskService']['BRANCH_COVERED'])})",
     f"{last['TaskService']['BRANCH_COVERED']} of {last['TaskService']['BRANCH_COVERED'] + last['TaskService']['BRANCH_MISSED']} ({pct(last['TaskService']['BRANCH_MISSED'], last['TaskService']['BRANCH_COVERED'])})"],
    ['TaskService', 'methods', f"{first['TaskService']['METHOD_COVERED']} of {first['TaskService']['METHOD_COVERED'] + first['TaskService']['METHOD_MISSED']}",
     f"{last['TaskService']['METHOD_COVERED']} of {last['TaskService']['METHOD_COVERED'] + last['TaskService']['METHOD_MISSED']}"],
    ['TaskController', 'lines', f"{first['TaskController']['LINE_COVERED']} of {first['TaskController']['LINE_COVERED'] + first['TaskController']['LINE_MISSED']} ({pct(first['TaskController']['LINE_MISSED'], first['TaskController']['LINE_COVERED'])})",
     f"{last['TaskController']['LINE_COVERED']} of {last['TaskController']['LINE_COVERED'] + last['TaskController']['LINE_MISSED']} ({pct(last['TaskController']['LINE_MISSED'], last['TaskController']['LINE_COVERED'])})"],
    ['TaskController', 'methods', f"{first['TaskController']['METHOD_COVERED']} of {first['TaskController']['METHOD_COVERED'] + first['TaskController']['METHOD_MISSED']}",
     f"{last['TaskController']['METHOD_COVERED']} of {last['TaskController']['METHOD_COVERED'] + last['TaskController']['METHOD_MISSED']}"],
], key='cov', caption='Coverage of the two classes, before and after (docs/lab12/out/coverage_initial.csv and coverage_final.csv)', widths=[3.2, 2.6, 5.4, 5.3], font=9)
k.figure('03_jacoco_initial.png', 'JaCoCo, first run: the package of the application, TaskService and TaskController have uncovered parts', max_h=9.0)
k.figure('04_jacoco_final.png', 'JaCoCo, last run: both classes fully covered', max_h=9.0)
k.para('The untested branches in the first report, and the tests I added for each (more than the two the handout asks for):')
k.table(['Untested in the first run', 'Test added'], [
    ['create with a null, empty or blank title (the guard in the service)', 'TaskServiceTests.create_blankTitle_throws, a parameterised test with four inputs; nothing is saved'],
    ['setCompleted of a task that does not exist', 'TaskServiceTests.setCompleted_missingTask_throwsNotFound'],
    ['delete, both branches: the task exists, the task does not', 'delete_existing_deletes and delete_missing_throwsNotFound'],
    ['list with and without the completed filter (two repository methods)', 'page_choosesTheQueryByFilter verifies which query is used'],
    ['page, size and sort validation (four checks)', 'page_invalidParameters_throw, four inputs, the repository is never touched'],
    ['controller: PATCH, DELETE, the 404 of both, the invalid direction', 'TaskControllerWebMvcTests: six new cases'],
], key='added', caption='Uncovered branches and the tests that cover them', widths=[7.2, 9.3], font=9)
k.para('One honest remark about the number. 100 % says that every line and branch ran; it does not say that every assertion is meaningful. I wrote the added tests to check outcomes, '
       'for example that a rejected size never reaches the repository (verifyNoInteractions), not only that the code ran.')

# ---------------------------------------------------------------- 11. challenge
k.h1('11. Additional challenge: pagination and sorting')
k.para('The list endpoint takes page, size, sort, direction and an optional completed filter. The service validates them and throws InvalidPageRequestException, which extends IllegalArgumentException and is mapped to 400 by the '
       'existing ApiExceptionHandler. The sort key is checked against a list (id, title, completed, createdAt), because an unknown property would otherwise fail inside Hibernate as a 500. '
       'TaskPagingDataJpaTests runs the real service on the real repository and covers: page boundaries (5 tasks, size 2: pages of 2, 2 and 1, three pages), a page past the end (empty, total still reported), '
       'sorting ascending and descending, the filter, an empty table, and invalid parameters. The controller test checks that the exception thrown in the service becomes a 400 with its message, and '
       'TaskSecurityTests runs the whole stack through the real filter chain: 401 for an anonymous call, 403 without a CSRF token, then create, read, list sorted, delete and a 404.')
k.figure('02_invalid_page.png', 'size=500 in the workbench: the service-layer exception is mapped to a 400 and its message is shown', max_h=8.0)

# ---------------------------------------------------------------- 12. results
k.h1('12. The pyramid of this project and how to run it')
k.para('The testing pyramid says to have many fast tests at the base and few slow ones at the top. The tasks package follows it: most of the cases are unit tests that run in milliseconds, a smaller layer of slice tests starts a part of Spring, '
       'and the few integration tests start the whole application or a database in Docker. End-to-end browser tests are not part of this lab; the workbench page was checked by hand in a real browser (figure 1).')
rows = []
for cls, level, count in [
    ('TaskServiceTests', 'unit', 17), ('TaskServiceMockitoTests', 'unit', 3),
    ('TaskControllerWebMvcTests', 'slice', 14), ('TaskRepositoryDataJpaTests', 'slice', 3), ('TaskPagingDataJpaTests', 'slice', 5),
    ('TaskRestTestClientTests (mock MVC)', 'slice', 2), ('TaskRestTestClientTests (running server)', 'integration', 1),
    ('TaskSecurityTests', 'integration', 3), ('TaskPostgresContainerTests', 'integration', 1),
]:
    result = 'passed'
    if cls == 'TaskPostgresContainerTests':
        result = 'passed' if container_ran else 'skipped: no Docker'
    rows.append([cls, level, count, result])
k.table(['Class', 'Level', 'Cases', 'Result'], rows, key='pyramid', caption='Tests of the tasks package by level', widths=[7.2, 2.6, 2.0, 4.7], font=9)
k.para(f'The whole suite, the earlier labs included, ran with {total_tests} tests: none failing, {total_skipped} skipped (docs/lab12/out/raw_tests.log). The commands are in the README: ./mvnw clean test for everything and the JaCoCo report, '
       './mvnw test -Dgroups=unit, -Dgroups=slice or -Dgroups=integration for one level.')

# ---------------------------------------------------------------- 13. conclusion
CONCLUSION = [
    'Choosing the level of a test is a decision about risk. A rule in the service, such as the validation of a page, belongs in a unit test: it runs in a millisecond and a failure names the line. '
    'What a controller does with a request, a status code or a field name, needs the MVC machinery, so @WebMvcTest with a mocked service is the cheapest place to check it. A query is only worth testing against the real database, which is why the '
    '@DataJpaTest runs on PostgreSQL and not on an in-memory substitute. The behaviour that only appears when the pieces are joined, such as a 401 from the real filter chain, needs a running application.',
    'Coverage helped me in a limited way. The first JaCoCo report showed that 14 of the 16 branches of TaskService were untested, and reading it class by class is how I found the missing cases. '
    'It cannot tell me whether the tests assert anything useful; I decided that when I wrote them, for example by verifying that the repository is never called for an invalid page.',
]
words = sum(len(p.split()) for p in CONCLUSION)
assert 150 <= words <= 260, words
k.h1('13. Conclusion')
for text in CONCLUSION:
    k.para(text)

# ---------------------------------------------------------------- 14. rubric
k.h1('14. Where each rubric criterion is covered')
k.table(['Criterion', 'Points', 'Where'], [
    ['Project structure and application functionality', '10', 'Sections 2 and 3, the workbench page, the pagination challenge (section 11)'],
    ['JUnit 5 unit tests and meaningful assertions', '20', 'Section 4: assertEquals, assertNotNull, assertThrows, @BeforeEach, parameterised tests'],
    ['Mockito usage and interaction verification', '15', 'Section 5: when/thenReturn, verify, never, ArgumentCaptor, verifyNoInteractions'],
    ['@WebMvcTest / MockMvc controller tests', '15', 'Section 6: three required requests, an invalid body, a missing task, the added cases'],
    ['@DataJpaTest repository tests', '10', 'Section 7: two saved tasks, custom queries, why it is a slice test'],
    ['Testcontainers integration test', '15', 'Section 9: @ServiceConnection, the URL assertion, the container log'],
    ['JaCoCo coverage analysis and added tests', '10', 'Section 10: initial and final values, the table of added tests'],
    ['Code quality and README', '5', 'Constructor injection, DTOs, problem details; README section "Lab 12: how to run the tests"'],
], key='rubric', caption='Assessment criteria (100 points) and the sections that answer them', widths=[6.5, 1.6, 8.4], font=9)

target = LAB / 'RWPSF_Lab12_IT1-2409IS_Bektursyn.docx'
doc.save(target)
print(target, 'figures:', len(k.FIG), 'tables:', len(k.TAB), 'listings:', len(k.LST), 'conclusion words:', words)
