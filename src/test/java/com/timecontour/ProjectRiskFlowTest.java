package com.timecontour;

import com.timecontour.notifications.internal.entity.NotificationKind;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.internal.config.RiskModelProperties;
import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatTurn;
import com.timecontour.ai.internal.provider.deepseek.DeepSeekChatClient;
import com.timecontour.ai.internal.provider.deepseek.DeepSeekChatResponse;
import com.timecontour.ai.internal.provider.deepseek.DeepSeekChoice;
import com.timecontour.ai.internal.provider.deepseek.DeepSeekResponseMessage;
import com.timecontour.ai.internal.provider.deepseek.DeepSeekRiskExplanationProvider;
import com.timecontour.ai.internal.service.chat.AssistantChatService;
import com.timecontour.notifications.internal.entity.UserNotification;
import com.timecontour.notifications.internal.repository.NotificationRepository;
import com.timecontour.projects.api.ProjectMemberAssigned;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.ai.api.dto.RiskRecommendation;
import com.timecontour.ai.api.dto.RiskShiftReportFact;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.risks.internal.service.*;
import com.timecontour.tasks.api.TaskFacade;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.hamcrest.Matchers;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("local")
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:project-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.liquibase.enabled=false", "app.demo=true",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.open-in-view=false",
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "app.security.auth-rate-limit.attempts=100",
    "spring.ai.model.chat=none",
    "app.jwt.secret=dGltZS1jb250b3VyLXRlc3Qtc2lnbmluZy1rZXktMzItYnl0ZXM=",
    "app.jwt.issuer=project-flow-test"
})
@TestInstance(Lifecycle.PER_CLASS)
@TestMethodOrder(OrderAnnotation.class)
class ProjectRiskFlowTest {
    private static final String PROJECTS = "/api/v1/projects";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock clock;

    private MockMvc mvc;

    private String manager;

    private String project;

    /**
     * Настраивает MockMvc и получает токен руководителя и идентификатор демонстрационного проекта.
     */
    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired FilterChainProxy security) throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        if (manager != null) {
            return;
        }
        ResultActions login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
            {"email":"manager@time-contour.local","password":"DemoPassword!2026"}
            """)).andExpect(status().isOk());
        manager = "Bearer " + value(login, "/accessToken");
        ResultActions projects = read(PROJECTS, manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].code").value("ZHK-SEVERNY"));
        project = PROJECTS + "/" + value(projects, "/items/0/id");
    }

    @Autowired
    private RiskScheduler riskScheduler;

    @Autowired
    private TaskFacade taskFacade;

    @Autowired
    private RiskTransactions riskTransactions;

    @Autowired
    private RiskAnalysis riskAnalysis;

    @Autowired
    private TransactionTemplate transactionTemplate;

    /**
     * Авторизует указанного демонстрационного пользователя и возвращает Bearer-заголовок.
     */
    private String login(String login) throws Exception {
        ResultActions result = send("/api/v1/auth/login", "", """
            {"email":"%s@time-contour.local","password":"DemoPassword!2026"}
            """.formatted(login)).andExpect(status().isOk());
        return "Bearer " + value(result, "/accessToken");
    }

    /**
     * Находит идентификатор задачи демонстрационного проекта по её коду.
     */
    private String task(String code) throws Exception {
        return value(read(project + "/tasks?q=" + code, manager).andExpect(status().isOk()), "/items/0/id");
    }

    @Autowired
    private AssistantChatService assistantChatService;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private NotificationRepository notificationRepository;

    /**
     * Проверяет локальные AI-провайдеры и запрет вызова или подписки на чат внутри транзакции.
     */
    @Test
    void localProvidersAndDeferredChatGuard() {
        assertTrue(context.getBeansOfType(DeepSeekChatClient.class).isEmpty());
        AssistantChatRequest question = new AssistantChatRequest(List.of(
            new ChatTurn("user", "План работ")));
        Flux<String> stream = assistantChatService.stream(question);
        assertThrows(IllegalStateException.class, () -> transactionTemplate.execute(s -> assistantChatService.stream(question)));
        assertThrows(IllegalStateException.class, () -> transactionTemplate.execute(s -> stream.blockFirst()));
        assertTrue(stream.blockFirst().startsWith("LOCAL_MOCK"));
    }

    /**
     * Проверяет ограниченное число запросов БД при загрузке структуры проекта.
     */
    @Test
    void organizationQueryCountIsBounded() throws Exception {
        Statistics statistics = context.getBean(EntityManagerFactory.class)
            .unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            read(project + "/organization", manager).andExpect(status().isOk())
                .andExpect(jsonPath("$.members[*].email").value(hasItem("worker@time-contour.local")));
            long count = statistics.getPrepareStatementCount();
            assertTrue(count > 0 && count <= 5, "Organization requested " + count + " statements");
            read(project + "/organization", login("worker")).andExpect(status().isOk())
                .andExpect(jsonPath("$.members[0].email").doesNotExist());
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    /**
     * Проверяет формирование общего JSON DeepSeek, запрет сетевого вызова внутри транзакции и отклонение невалидного ответа через подмену клиента.
     */
    @Test
    void productionAdapterRejectsTransactionsAndInvalidJsonWithoutRealHttp() {
        AtomicInteger calls = new AtomicInteger();
        UUID taskId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        LocalDate date = LocalDate.now(clock);
        DeepSeekChatClient stub = (auth, body) -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(2, body.messages().size());
            String instructions = body.messages().getFirst().content();
            assertTrue(instructions.contains("Не ограничивайся одним кодом задачи"));
            assertTrue(instructions.contains("Объединяй повторяющиеся наблюдения"));
            assertTrue(instructions.contains("Не копируй строки отчёта как перечень полей"));
            assertTrue(instructions.contains("Даты оформляй в формате ДД.ММ.ГГГГ"));
            assertTrue(instructions.contains("Не придумывай фактические даты начала или завершения"));
            JsonNode payload = objectMapper.readTree(body.messages().getLast().content());
            assertEquals(taskId.toString(), payload.at("/tasks/0/id").asText());
            assertEquals(taskId.toString(), payload.at("/taskIdsToAnalyze/0").asText());
            assertEquals(reportId.toString(), payload.at("/shiftReports/0/id").asText());
            assertEquals(taskId.toString(), payload.at("/shiftReports/0/taskIds/0").asText());
            assertTrue(payload.path("shiftReport").isMissingNode());
            String content = calls.incrementAndGet() == 1 ? "{\"risks\":[]}" : "{\"unexpected\":[]}";
            return new DeepSeekChatResponse(List.of(
                new DeepSeekChoice(
                    new DeepSeekResponseMessage(content))));
        };
        DeepSeekRiskExplanationProvider client = new DeepSeekRiskExplanationProvider(stub, objectMapper, "test", "test", new RiskModelProperties(0.1, 4000));
        RiskTaskFact fact = new RiskTaskFact(taskId, "T-1", "Проверка", null, "Отдел", "OPEN",
            date, date.plusDays(2), null, false, List.of(), List.of());
        RiskContext input = new RiskContext("test", date, List.of(fact), List.of(taskId),
            List.of(new RiskShiftReportFact(reportId, date, "Отчёт", List.of(taskId))));
        assertThrows(IllegalStateException.class, () -> transactionTemplate.execute(s -> client.explain(input)));
        assertEquals(0, calls.get());
        assertTrue(client.explain(input).risks().isEmpty());
        assertThrows(IllegalStateException.class, () -> client.explain(input));
    }

    /**
     * Проверяет однократное получение уведомления после фиксации транзакции и отсутствие доставки при откате.
     */
    @Test
    void eventsAreDeliveredOnceAfterCommit() throws Exception {
        UUID id = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID user = UUID.fromString(value(read("/api/v1/users/me", manager), "/id"));
        ProjectMemberAssigned event = new ProjectMemberAssigned(UUID.randomUUID(), id, UUID.randomUUID(), user, clock.instant());
        long before = notificationRepository.countByUserId(user);
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(event);
            status.setRollbackOnly();
        });
        assertEquals(before, notificationRepository.countByUserId(user));
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(event);
            eventPublisher.publishEvent(event);
        });
        assertEquals(before + 1, notificationRepository.countByUserId(user));
    }

    /**
     * Проверяет ограниченное количество SQL-запросов для списков задач и рисков.
     */
    @Test
    void taskAndRiskFeedsUseBoundedQueries() throws Exception {
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        read(project + "/tasks", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(Matchers.greaterThan(1)));
        assertTrue(statistics.getPrepareStatementCount() <= 7, () -> "Task queries: " + statistics.getPrepareStatementCount());
        String taskId = task("W-002");
        statistics.clear();
        read(project + "/tasks/" + taskId + "/risks?current=true", manager).andExpect(status().isOk());
        assertTrue(statistics.getPrepareStatementCount() <= 10, () -> "Risk queries: " + statistics.getPrepareStatementCount());
    }

    /**
     * Проверяет право рабочего комментировать свою задачу и запрет недоступных действий и смены статуса.
     */
    @Test
    void workerCanCommentButCannotChangeStatus() throws Exception {
        String worker = login("worker");
        String url = project + "/tasks/" + task("W-002");
        read(url, worker).andExpect(status().isOk()).andExpect(jsonPath("$.task.actions", hasItem("comment")));
        read(project + "/tasks/" + task("S-001"), worker).andExpect(status().isForbidden());
        read(project + "/candidates", worker).andExpect(status().isForbidden());
        String note = """
            {"text":"Проверили плитку","requestId":"%s"}
            """.formatted(UUID.randomUUID());
        send(url + "/comments", worker, note).andExpect(status().isCreated());
        send(url + "/accept", worker, "{}").andExpect(status().isForbidden());
        String version = value(read(url, worker), "/task/version");
        mvc.perform(MockMvcRequestBuilders.patch(url + "/status").header("Authorization", worker)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"version\":" + version + "}"))
            .andExpect(status().isForbidden());
        read("/api/v1/notifications", worker).andExpect(jsonPath("$.items[*].kind", hasItem("success")));
    }

    /**
     * Проверяет общий анализ проекта, создание и версионирование рисков и отбрасывание устаревших результатов.
     */
    @Test
    @Order(1)
    void backgroundChecksAreGroupedVersionedAndRejectStaleResults() throws Exception {
        String worker = login("worker");
        UUID id = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        String target = task("W-002");
        String taskUrl = project + "/tasks/" + target;
        String versionBeforeClaim = value(read(taskUrl, manager), "/task/version");
        long previousLock = taskLockVersion(UUID.fromString(target));
        RiskJob job = riskTransactions.prepare(id);
        assertNotNull(job);
        assertTrue(taskLockVersion(UUID.fromString(target)) > previousLock);
        assertEquals(versionBeforeClaim, value(read(taskUrl, manager), "/task/version"));
        assertEquals(3, job.input().tasks().size());
        assertEquals(job.taskClaim().reservedTaskIds(), job.input().taskIdsToAnalyze());
        assertNull(riskTransactions.prepare(id));
        assertThrows(RuntimeException.class, () -> transactionTemplate.execute(s -> riskAnalysis.analyze(job.input())));
        send(project + "/tasks/" + target + "/comments", worker, """
            {"text":"Ждём материалы","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        riskTransactions.commit(job, riskAnalysis.analyze(job.input()));
        read(project + "/risks", worker).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        String preview = project + "/tasks/" + target + "/risks/preview";
        read(preview, worker).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        riskScheduler.run();
        ResultActions feed = read(project + "/risks", worker).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].relatedTasks.affectedTaskIds", hasItem(target)))
            .andExpect(jsonPath("$.analysis.blocked").value(1))
            .andExpect(jsonPath("$.provider").value("LOCAL_MOCK")).andExpect(jsonPath("$.total").value(1));
        read(preview, worker).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(value(feed, "/items/0/id")))
            .andExpect(jsonPath("$[0].evidence").doesNotExist());
        read(preview, login("admin")).andExpect(status().isForbidden());
        read(project + "/risks/summary", manager).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.severities." + value(feed, "/items/0/severity")).value(1));
        String riskUrl = project + "/risks/" + value(feed, "/items/0/id");
        String initialVersion = value(feed, "/items/0/version");
        mvc.perform(MockMvcRequestBuilders.patch(riskUrl).header("Authorization", manager)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACKNOWLEDGED\",\"version\":" + initialVersion + "}"))
            .andExpect(status().isNoContent());
        mvc.perform(MockMvcRequestBuilders.patch(riskUrl).header("Authorization", manager)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\",\"version\":" + initialVersion + "}"))
            .andExpect(status().isConflict());
        assertTrue(taskFacade.candidates(id).isEmpty());
        riskScheduler.run();
        assertEquals(value(feed, "/items/0/id"), value(read(project + "/risks", worker), "/items/0/id"));
        send(project + "/tasks/" + target + "/comments", worker, """
            {"text":"Новости поставки","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        riskScheduler.run();
        read(project + "/tasks/" + target + "/risks", worker).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        ResultActions next = read(project + "/risks", worker).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].status").value("ACKNOWLEDGED"))
            .andExpect(jsonPath("$.items[0].createdAt").isString())
            .andExpect(jsonPath("$.items[0].taskId").doesNotExist())
            .andExpect(jsonPath("$.items[0].category").doesNotExist())
            .andExpect(jsonPath("$.items[0].lastDetectedAt").doesNotExist());
        assertNotEquals(value(feed, "/items/0/id"), value(next, "/items/0/id"));
        read(project + "/tasks/" + target + "/risks?current=false", worker)
            .andExpect(jsonPath("$.items[0].id").value(value(feed, "/items/0/id")));
        read(project + "/risks", login("admin")).andExpect(status().isForbidden());
    }

    /**
     * Проверяет замену истёкшего резервирования, недопустимость старого результата и сохранение истории рисков при повторной ошибке.
     */
    @Test
    @Order(2)
    void retryKeepsHistoryAndExpiredClaimsAreReplaced() throws Exception {
        UUID id = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID task = UUID.fromString(task("W-002"));
        String before = value(read(project + "/risks", manager), "/items/0/id");
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("update tasks set ai_analysis_status='PENDING', ai_available_at=null where id=?").setParameter(1, task).executeUpdate());
        RiskJob old = riskTransactions.prepare(id);
        assertNotNull(old);
        assertTrue(old.taskClaim().reservedTaskIds().contains(task));
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("update tasks set ai_available_at=current_timestamp - interval '1' hour where project_id=?").setParameter(1, id).executeUpdate());
        RiskJob replacement = riskTransactions.prepare(id);
        assertNotNull(replacement);
        assertTrue(replacement.taskClaim().reservedTaskIds().contains(task));
        riskTransactions.commit(old, riskAnalysis.analyze(old.input()));
        assertEquals("PROCESSING", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, task).getSingleResult());
        riskTransactions.failed(replacement);
        assertTrue(taskFacade.candidates(id).isEmpty());
        assertEquals(before, value(read(project + "/risks", manager), "/items/0/id"));
        assertEquals("RETRY", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?").setParameter(1, task).getSingleResult());
    }

    /**
     * Проверяет запрет связи задачи с собой, обратного дубликата связи и корректность контекста графа.
     */
    @Test
    void relationCycleAndReverseDuplicate() throws Exception {
        String a = task("S-001"), b = task("W-002"), c = task("W-003");
        String url = project + "/tasks/" + a + "/relations";
        String link = "{\"relatedTaskId\":\"%s\"}";
        send(url, manager, link.formatted(a)).andExpect(status().isBadRequest());
        send(url, manager, link.formatted(b)).andExpect(status().isConflict());
        send(url, manager, link.formatted(c)).andExpect(status().isCreated());
        send(project + "/tasks/" + c + "/relations", manager, link.formatted(a)).andExpect(status().isConflict());
        List<UUID> contextIds = taskFacade.contextSnapshots(UUID.fromString(project.substring(project.lastIndexOf('/') + 1)),
            List.of(UUID.fromString(a)), List.of()).stream().map(snapshot -> snapshot.id()).toList();
        assertEquals(Set.of(UUID.fromString(a), UUID.fromString(b), UUID.fromString(c)), Set.copyOf(contextIds));
    }

    /**
     * Проверяет идемпотентность конкурентных комментариев и последовательность переходов статуса задачи.
     */
    @Test
    @Order(3)
    void parallelCommentsAndStatusLifecycle() throws Exception {
        String unit = value(read(PROJECTS, login("brigadier")), "/items/0/departmentId");
        String created = value(send(project + "/tasks", manager, """
            {"departmentId":"%s","code":"L-1","title":"Проверка","plannedStart":"2026-01-01","plannedEnd":"2026-02-01"}
            """.formatted(unit)).andExpect(status().isCreated()), "");
        String url = project + "/tasks/" + created;
        String note = """
            {"text":"Завершено","requestId":"%s"}
            """.formatted(UUID.randomUUID());
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<String> callable = () ->
                value(send(url + "/comments", manager, note).andExpect(status().isCreated()), "");
            Future<String> first = pool.submit(callable);
            Future<String> second = pool.submit(callable);
            assertEquals(first.get(), second.get());
        }
        read(url + "/comments", manager).andExpect(jsonPath("$.total").value(1));
        send(url + "/submit", manager, "{}").andExpect(status().isCreated());
        send(url + "/return", manager, "{\"comment\":\"Проверить углы\"}").andExpect(status().isCreated());
        read(url + "/comments", manager).andExpect(jsonPath("$.total").value(2));
        send(url + "/submit", manager, "{}").andExpect(status().isCreated());
        send(url + "/accept", manager, "{}").andExpect(status().isCreated());
        read(url, manager).andExpect(jsonPath("$.task.status").value("ACCEPTED"));
    }

    /**
     * Проверяет, что FAILED остаётся только контекстом, а изменение задачи сбрасывает попытки.
     */
    @Test
    @Order(4)
    void failedTaskIsContextOnlyAndResetsAfterActualChange() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID failedTaskId = UUID.fromString(task("W-002"));
        UUID linkedTaskId = UUID.fromString(task("S-001"));
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='PENDING', ai_attempts=0, ai_available_at=null where id in (?,?)
            """).setParameter(1, failedTaskId).setParameter(2, linkedTaskId).executeUpdate());
        for (int attempt = 1; attempt <= 3; attempt++) {
            RiskJob job = riskTransactions.prepare(projectId);
            assertTrue(job.taskClaim().reservedTaskIds().contains(failedTaskId));
            riskTransactions.failed(job);
            if (attempt < 3) {
                transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
                    update tasks set ai_available_at=current_timestamp - interval '1' hour where id=?
                    """).setParameter(1, failedTaskId).executeUpdate());
            }
        }
        assertEquals("FAILED", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult());
        assertFalse(taskFacade.candidates(projectId).contains(failedTaskId));
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='PENDING',ai_attempts=0,ai_available_at=null where id=?
            """).setParameter(1, linkedTaskId).executeUpdate());
        RiskJob job = riskTransactions.prepare(projectId);
        assertNotNull(job);
        assertTrue(job.input().tasks().stream().anyMatch(snapshot -> snapshot.id().equals(failedTaskId)));
        assertFalse(job.taskClaim().reservedTaskIds().contains(failedTaskId));
        riskTransactions.commit(job, new RiskAnalysisResult(List.of()));
        assertEquals("FAILED", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult());
        send(project + "/tasks/" + failedTaskId + "/comments", manager, """
            {"text":"Изменились условия","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        assertTrue(taskFacade.candidates(projectId).contains(failedTaskId));
        assertEquals(0, ((Number) entityManager.createNativeQuery("select ai_attempts from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult()).intValue());
    }

    /**
     * Проверяет уникальность отчёта, права доступа, обработку старого снимка и лимит повторных попыток.
     */
    @Test
    @Order(5)
    void shiftReportsAreUniqueAndAnalysisRejectsOldSnapshot() throws Exception {
        String foreman = login("foreman");
        String worker = login("worker");
        String taskId = task("W-002");
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        String body = """
            {"reportDate":"2026-01-01","description":"Требуется проверка поставки","taskIds":["%s"]}
            """.formatted(taskId);
        String reportId = value(send(project + "/reports", foreman, body).andExpect(status().isCreated()), "");
        send(project + "/reports", foreman, body).andExpect(status().isConflict());
        String reportUrl = project + "/reports/" + reportId;
        String contentVersion = value(read(reportUrl, foreman), "/report/version");
        read(reportUrl, manager).andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].id").value(taskId));
        read(reportUrl, login("supply")).andExpect(status().isForbidden());
        read(reportUrl, worker).andExpect(status().isForbidden());
        read(project + "/reports", manager).andExpect(jsonPath("$.items[0].id").value(reportId));
        read(project + "/reports", login("supply")).andExpect(jsonPath("$.total").value(0));

        // Связанная задача уже проверена, но должна попадать в контекст отчёта.
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='ANALYZED',ai_attempts=0,ai_available_at=null where id=?
            """).setParameter(1, UUID.fromString(taskId)).executeUpdate());
        RiskJob job = riskTransactions.prepare(projectId);
        assertNotNull(job);
        assertTrue(job.input().tasks().stream().anyMatch(task -> task.id().equals(UUID.fromString(taskId))));
        assertFalse(job.taskClaim().reservedTaskIds().contains(UUID.fromString(taskId)));
        assertEquals(List.of(UUID.fromString(reportId)), job.input().shiftReports().stream().map(report -> report.id()).toList());
        String version = value(read(reportUrl, foreman), "/report/version");
        assertEquals(contentVersion, version);
        assertTrue(((Number) entityManager.createNativeQuery("select lock_version from shift_reports where id=?")
            .setParameter(1, UUID.fromString(reportId)).getSingleResult()).longValue() > 0);
        String update = """
            {"reportDate":"2026-01-01","description":"Уточнили результаты смены","taskIds":["%s"],"version":%s}
            """.formatted(taskId, version);
        mvc.perform(MockMvcRequestBuilders.put(reportUrl).header("Authorization", manager)
            .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.put(reportUrl).header("Authorization", foreman)
            .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isNoContent());
        riskTransactions.commit(job, riskAnalysis.analyze(job.input()));
        read(reportUrl, foreman).andExpect(jsonPath("$.report.aiStatus").value("PENDING"));
        riskScheduler.run();
        read(reportUrl, foreman).andExpect(jsonPath("$.report.aiStatus").value("ANALYZED"));
        UUID reportUuid = UUID.fromString(reportId);
        for (int commentIndex = 0; commentIndex < 12; commentIndex++) {
            send(project + "/tasks/" + taskId + "/comments", foreman, """
                {"text":"Комментарий %d","requestId":"%s"}
                """.formatted(commentIndex, UUID.randomUUID())).andExpect(status().isCreated());
        }
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update shift_reports set ai_status='PENDING', ai_attempts=0, ai_available_at=null where id=?
            """).setParameter(1, reportUuid).executeUpdate());
        for (int attempt = 1; attempt <= 3; attempt++) {
            RiskJob failedJob = riskTransactions.prepare(projectId);
            assertNotNull(failedJob);
            assertEquals(10, failedJob.input().tasks().stream().filter(task -> task.id().equals(UUID.fromString(taskId)))
                .findFirst().orElseThrow().comments().size());
            riskTransactions.failed(failedJob);
            transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
                update shift_reports set ai_available_at=current_timestamp - interval '1' hour where id=?
                """).setParameter(1, reportUuid).executeUpdate());
        }
        read(reportUrl, foreman).andExpect(jsonPath("$.report.aiStatus").value("FAILED"));
        assertNull(riskTransactions.prepare(projectId));
    }

    /**
     * Проверяет один вызов на проект, независимые резервирования и попытки обеих очередей, дедупликацию задач и расход квоты.
     */
    @Test
    @Order(6)
    void schedulerSendsOneProjectPayloadWithIndependentClaimsAndNoDuplicateTasks() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID pendingTask = UUID.fromString(task("W-002"));
        UUID retryTask = UUID.fromString(task("S-001"));
        UUID expiredTask = UUID.fromString(task("W-003"));
        UUID analyzedTask = UUID.fromString(task("L-1"));
        UUID failedTask = createAnalysisTask("BATCH-FAILED");
        UUID delayedTask = createAnalysisTask("BATCH-DELAYED");
        UUID busyTask = createAnalysisTask("BATCH-BUSY");

        UUID pendingReport = createAnalysisReport("2026-01-02", pendingTask, analyzedTask, failedTask);
        UUID retryReport = createAnalysisReport("2026-01-03", pendingTask, delayedTask, busyTask);
        UUID expiredReport = createAnalysisReport("2026-01-04", retryTask, expiredTask, failedTask);
        UUID delayedReport = createAnalysisReport("2026-01-05", pendingTask);
        UUID failedReport = createAnalysisReport("2026-01-06", failedTask);

        transactionTemplate.executeWithoutResult(status -> {
            updateTaskAnalysis(projectId, pendingTask, "PENDING", 0, false);
            updateTaskAnalysis(projectId, retryTask, "RETRY", 1, true);
            updateTaskAnalysis(projectId, expiredTask, "PROCESSING", 1, true);
            updateTaskAnalysis(projectId, analyzedTask, "ANALYZED", 0, true);
            updateTaskAnalysis(projectId, failedTask, "FAILED", 3, true);
            updateTaskAnalysis(projectId, delayedTask, "RETRY", 1, false);
            updateTaskAnalysis(projectId, busyTask, "PROCESSING", 1, false);
            updateReportAnalysis(projectId, pendingReport, "PENDING", 0, false);
            updateReportAnalysis(projectId, retryReport, "RETRY", 1, true);
            updateReportAnalysis(projectId, expiredReport, "PROCESSING", 2, true);
            updateReportAnalysis(projectId, delayedReport, "RETRY", 1, false);
            updateReportAnalysis(projectId, failedReport, "FAILED", 3, true);
        });
        int usedBefore = quotaUsed(projectId);
        ProjectAccess schedulerProjectAccess = mock(ProjectAccess.class);
        when(schedulerProjectAccess.projectIds()).thenReturn(List.of(projectId));
        RiskAnalysis provider = mock(RiskAnalysis.class);
        AtomicReference<RiskContext> captured = new AtomicReference<>();
        when(provider.analyze(any(RiskContext.class))).thenAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            RiskContext payload = invocation.getArgument(0);
            captured.set(payload);
            assertEquals(1, taskAttempts(pendingTask));
            assertEquals(2, taskAttempts(retryTask));
            assertEquals(2, taskAttempts(expiredTask));
            assertEquals(0, taskAttempts(analyzedTask));
            assertEquals(3, taskAttempts(failedTask));
            assertEquals(1, taskAttempts(delayedTask));
            assertEquals(1, taskAttempts(busyTask));
            assertEquals(3, reportAttempts(expiredReport));
            return new RiskAnalysisResult(List.of());
        });
        new RiskScheduler(schedulerProjectAccess, riskTransactions, provider).run();
        verify(provider, times(1)).analyze(any(RiskContext.class));
        RiskContext payload = captured.get();
        Set<UUID> allTaskIds = Set.of(pendingTask, retryTask, expiredTask, analyzedTask, failedTask, delayedTask, busyTask);
        assertEquals(allTaskIds, payload.tasks().stream().map(RiskTaskFact::id).collect(Collectors.toSet()));
        assertEquals(allTaskIds.size(), payload.tasks().size());
        assertEquals(Set.of(pendingTask, retryTask, expiredTask), Set.copyOf(payload.taskIdsToAnalyze()));
        assertEquals(Set.of(pendingReport, retryReport, expiredReport),
            payload.shiftReports().stream().map(report -> report.id()).collect(Collectors.toSet()));
        assertEquals(Set.of(pendingTask, analyzedTask, failedTask), Set.copyOf(payload.shiftReports().stream()
            .filter(report -> report.id().equals(pendingReport)).findFirst().orElseThrow().taskIds()));
        assertEquals(10, payload.tasks().stream().filter(task -> task.id().equals(pendingTask))
            .findFirst().orElseThrow().comments().size());
        assertEquals(usedBefore + 1, quotaUsed(projectId));
        assertEquals("ANALYZED", taskAnalysisStatus(pendingTask));
        assertEquals("ANALYZED", taskAnalysisStatus(retryTask));
        assertEquals("ANALYZED", taskAnalysisStatus(expiredTask));
        assertEquals("ANALYZED", taskAnalysisStatus(analyzedTask));
        assertEquals("FAILED", taskAnalysisStatus(failedTask));
        assertEquals("RETRY", taskAnalysisStatus(delayedTask));
        assertEquals("PROCESSING", taskAnalysisStatus(busyTask));
        assertEquals("ANALYZED", reportAnalysisStatus(pendingReport));
        assertEquals("ANALYZED", reportAnalysisStatus(retryReport));
        assertEquals("ANALYZED", reportAnalysisStatus(expiredReport));
        assertEquals("RETRY", reportAnalysisStatus(delayedReport));
        assertEquals("FAILED", reportAnalysisStatus(failedReport));
        new RiskScheduler(schedulerProjectAccess, riskTransactions, provider).run();
        verify(provider, times(1)).analyze(any(RiskContext.class));
        assertEquals(usedBefore + 1, quotaUsed(projectId));
    }

    /**
     * Проверяет отклонение общего результата при изменении контекстной задачи без перезаписи её новой версии.
     */
    @Test
    @Order(7)
    void changingContextOnlyTaskInvalidatesEntireBatchWithoutOverwritingNewVersion() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID pendingTask = UUID.fromString(task("W-002"));
        UUID contextTask = UUID.fromString(task("BATCH-FAILED"));
        UUID reportId = createAnalysisReport("2026-01-07", pendingTask, contextTask);
        transactionTemplate.executeWithoutResult(status -> {
            updateTaskAnalysis(projectId, pendingTask, "PENDING", 0, false);
            updateTaskAnalysis(projectId, contextTask, "FAILED", 3, true);
        });
        RiskJob job = riskTransactions.prepare(projectId);
        assertNotNull(job);
        assertTrue(job.taskClaim().reservedTaskIds().contains(pendingTask));
        assertFalse(job.taskClaim().reservedTaskIds().contains(contextTask));
        assertTrue(job.input().tasks().stream().anyMatch(task -> task.id().equals(contextTask)));
        send(project + "/tasks/" + contextTask + "/comments", manager, """
            {"text":"Новые данные контекста","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());

        riskTransactions.commit(job, riskAnalysis.analyze(job.input()));
        assertEquals("PENDING", taskAnalysisStatus(contextTask));
        assertEquals("PENDING", taskAnalysisStatus(pendingTask));
        assertEquals("PENDING", reportAnalysisStatus(reportId));
        assertEquals(0, taskAttempts(contextTask));
        assertEquals(0, taskAttempts(pendingTask));
        assertEquals(0, reportAttempts(reportId));
    }

    /**
     * Проверяет общий откат резервирований задач и отчётов при исчерпании проектной квоты.
     */
    @Test
    @Order(8)
    void exhaustedQuotaRollsBackBothReservations() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID pendingTask = UUID.fromString(task("W-002"));
        UUID reportId = createAnalysisReport("2026-01-08", pendingTask);
        int previousLimit = ((Number) entityManager.createNativeQuery("select daily_limit from project_ai_usage where project_id=?")
            .setParameter(1, projectId).getSingleResult()).intValue();
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery(
                "update project_ai_usage set daily_limit=used where project_id=?")
            .setParameter(1, projectId).executeUpdate());
        try {
            assertThrows(RiskTransactions.BudgetExhausted.class, () -> riskTransactions.prepare(projectId));
            assertEquals("PENDING", taskAnalysisStatus(pendingTask));
            assertEquals("PENDING", reportAnalysisStatus(reportId));
            assertEquals(0, taskAttempts(pendingTask));
            assertEquals(0, reportAttempts(reportId));
        } finally {
            transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery(
                    "update project_ai_usage set daily_limit=? where project_id=?")
                .setParameter(1, previousLimit).setParameter(2, projectId).executeUpdate());
        }
    }

    /**
     * Проверяет переход обеих очередей в FAILED после истечения третьей попытки без нового AI-вызова.
     */
    @Test
    @Order(9)
    void expiredThirdAttemptIsTerminalForBothQueuesAndDoesNotCallAi() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID taskId = UUID.fromString(task("W-002"));
        UUID reportId = createAnalysisReport("2026-01-09", taskId);
        transactionTemplate.executeWithoutResult(status -> {
            entityManager.createNativeQuery("""
                update tasks set ai_analysis_status='ANALYZED', ai_attempts=0, ai_available_at=null where project_id=?
                """).setParameter(1, projectId).executeUpdate();
            entityManager.createNativeQuery("""
                update shift_reports set ai_status='ANALYZED', ai_attempts=0, ai_available_at=null where project_id=?
                """).setParameter(1, projectId).executeUpdate();
            updateTaskAnalysis(projectId, taskId, "PROCESSING", 3, true);
            updateReportAnalysis(projectId, reportId, "PROCESSING", 3, true);
        });
        int usedBefore = quotaUsed(projectId);
        assertNull(riskTransactions.prepare(projectId));
        assertEquals("FAILED", taskAnalysisStatus(taskId));
        assertEquals("FAILED", reportAnalysisStatus(reportId));
        assertEquals(3, taskAttempts(taskId));
        assertEquals(3, reportAttempts(reportId));
        assertEquals(usedBefore, quotaUsed(projectId));
        assertNull(riskTransactions.prepare(projectId));
    }

    /** Проверяет два риска одного пакета, перестановку UUID, историю и уведомления при повышении критичности. */
    @Test
    @Order(10)
    void projectRisksKeepHistoryAcrossReorderedLinks() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID managerId = UUID.fromString(value(read("/api/v1/users/me", manager), "/id"));
        UUID first = createAnalysisTask("RISK-A");
        UUID second = createAnalysisTask("RISK-B");
        UUID third = createAnalysisTask("RISK-C");
        String url = project + "/tasks/" + first + "/risks";
        RiskFinding original = finding(List.of(first, second), List.of(second, third), "HIGH");
        RiskFinding reordered = finding(List.of(second, first), List.of(third, second), "HIGH");
        RiskFinding different = finding(List.of(third), List.of(second), "LOW");
        long before = notificationRepository.countByUserId(managerId);
        riskTransactions.commit(riskTransactions.prepare(projectId),
            new RiskAnalysisResult(List.of(original, reordered, different)));
        assertEquals(before + 2, notificationRepository.countByUserId(managerId));
        read(project + "/tasks/" + second + "/risks", manager).andExpect(jsonPath("$.total").value(2));
        String firstVersion = value(read(url, manager).andExpect(jsonPath("$.total").value(1)), "/items/0/id");
        mvc.perform(MockMvcRequestBuilders.patch(project + "/risks/" + firstVersion).header("Authorization", manager)
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\",\"version\":0}"))
            .andExpect(status().isNoContent());

        createAnalysisReport("2026-02-01", first, second, third);
        riskTransactions.commit(riskTransactions.prepare(projectId), new RiskAnalysisResult(List.of(reordered)));
        read(url + "?current=true", manager).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].status").value("RESOLVED"));
        assertEquals(before + 2, notificationRepository.countByUserId(managerId));

        createAnalysisReport("2026-02-02", first, second, third);
        riskTransactions.commit(riskTransactions.prepare(projectId),
            new RiskAnalysisResult(List.of(finding(List.of(first, second), List.of(second, third), "CRITICAL"))));
        read(url + "?current=false", manager).andExpect(jsonPath("$.total").value(2));
        read(url + "?current=true", manager).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].status").value("OPEN"));
        assertEquals(before + 3, notificationRepository.countByUserId(managerId));
    }

    /** Проверяет, что после истечения аренды старый обработчик не может отменить новую попытку. */
    @Test
    @Order(11)
    void lateFailuresCannotReleaseNewReservations() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID taskId = createAnalysisTask("RESTART");
        UUID reportId = createAnalysisReport("2026-02-03", taskId);
        RiskJob first = riskTransactions.prepare(projectId);
        transactionTemplate.executeWithoutResult(status -> {
            updateTaskAnalysis(projectId, taskId, "PROCESSING", 1, true);
            updateReportAnalysis(projectId, reportId, "PROCESSING", 1, true);
        });
        RiskJob second = riskTransactions.prepare(projectId);
        assertNotNull(second);
        riskTransactions.failed(first);
        assertEquals("PROCESSING", taskAnalysisStatus(taskId));
        assertEquals("PROCESSING", reportAnalysisStatus(reportId));
        assertEquals(2, taskAttempts(taskId));
        assertEquals(2, reportAttempts(reportId));
        riskTransactions.commit(second, new RiskAnalysisResult(List.of()));
        assertEquals("ANALYZED", taskAnalysisStatus(taskId));
        assertEquals("ANALYZED", reportAnalysisStatus(reportId));
    }

    /** Формирует результат AI для тестов без сетевого вызова. */
    private RiskFinding finding(List<UUID> causes, List<UUID> affected, String severity) {
        return new RiskFinding(causes, affected, severity, "Риск задержки", "Задерживается поставка",
            List.of("Срок отгрузки изменён"), "Сдвиг графика",
            List.of(new RiskRecommendation("Проверить поставку", "PROJECT_MANAGER")));
    }

    /**
     * Создаёт задачу через публичный API для тестов общего пакета.
     */
    private UUID createAnalysisTask(String code) throws Exception {
        String departmentId = value(read(PROJECTS, login("brigadier")), "/items/0/departmentId");
        return UUID.fromString(value(send(project + "/tasks", manager, """
            {"departmentId":"%s","code":"%s","title":"Проверка пакета",
             "plannedStart":"2026-01-01","plannedEnd":"2027-01-01"}
            """.formatted(departmentId, code)).andExpect(status().isCreated()), ""));
    }

    /**
     * Создаёт отчёт руководителя с указанными связанными задачами.
     */
    private UUID createAnalysisReport(String date, UUID... taskIds) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "reportDate", date, "description", "Сменный отчёт " + date, "taskIds", List.of(taskIds)));
        return UUID.fromString(value(send(project + "/reports", manager, body).andExpect(status().isCreated()), ""));
    }

    /**
     * Устанавливает состояние очереди задачи, включая срок резервирования и повторной попытки.
     */
    private void updateTaskAnalysis(UUID projectId, UUID taskId, String state, int attempts, boolean due) {
        entityManager.createNativeQuery("""
                update tasks set ai_analysis_status=?, ai_attempts=?, ai_available_at=? where project_id=? and id=?
                """).setParameter(1, state).setParameter(2, attempts)
            .setParameter(3, Set.of("RETRY", "PROCESSING").contains(state)
                ? clock.instant().plusSeconds(due ? -3600 : 3600) : null)
            .setParameter(4, projectId).setParameter(5, taskId).executeUpdate();
    }

    /**
     * Устанавливает независимое состояние очереди отчёта.
     */
    private void updateReportAnalysis(UUID projectId, UUID reportId, String state, int attempts, boolean due) {
        entityManager.createNativeQuery("""
                update shift_reports set ai_status=?, ai_attempts=?, ai_available_at=? where project_id=? and id=?
                """).setParameter(1, state).setParameter(2, attempts)
            .setParameter(3, Set.of("RETRY", "PROCESSING").contains(state)
                ? clock.instant().plusSeconds(due ? -3600 : 3600) : null)
            .setParameter(4, projectId).setParameter(5, reportId).executeUpdate();
    }

    /**
     * Возвращает сохранённое число попыток AI-анализа тестовой задачи.
     */
    private int taskAttempts(UUID taskId) {
        return ((Number) entityManager.createNativeQuery("select ai_attempts from tasks where id=?")
            .setParameter(1, taskId).getSingleResult()).intValue();
    }

    /**
     * Возвращает сохранённое число попыток AI-анализа тестового отчёта.
     */
    private int reportAttempts(UUID reportId) {
        return ((Number) entityManager.createNativeQuery("select ai_attempts from shift_reports where id=?")
            .setParameter(1, reportId).getSingleResult()).intValue();
    }

    /**
     * Возвращает расход дневной квоты тестового проекта.
     */
    private int quotaUsed(UUID projectId) {
        return ((Number) entityManager.createNativeQuery("select used from project_ai_usage where project_id=?")
            .setParameter(1, projectId).getSingleResult()).intValue();
    }

    /**
     * Возвращает сохранённое состояние AI-анализа тестовой задачи.
     */
    private String taskAnalysisStatus(UUID taskId) {
        return (String) entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, taskId).getSingleResult();
    }

    /**
     * Возвращает сохранённое состояние AI-анализа тестового отчёта.
     */
    private String reportAnalysisStatus(UUID reportId) {
        return (String) entityManager.createNativeQuery("select ai_status from shift_reports where id=?")
            .setParameter(1, reportId).getSingleResult();
    }

    /**
     * Проверяет назначение и замену руководителя администратором без предоставления ему операционных прав проекта.
     */
    @Test
    void adminAppointsAndReplacesManagerWithoutGrantingOperationalAccess() throws Exception {
        String admin = login("admin");
        String leader = value(read("/api/v1/users/me", manager), "/id");
        String foreman = login("foreman");
        String person = value(read("/api/v1/users/me", foreman), "/id");
        String body = """
            {"code":"TEST-ORG","name":"Тест полномочий","timezone":"UTC","planStartDate":"2026-01-01",
            "planEndDate":"2027-01-01","managerId":"%s"}
            """.formatted(leader);
        String projectTwo = PROJECTS + "/" + value(send(PROJECTS, admin, body).andExpect(status().isCreated()), "");
        String unit = value(send(projectTwo + "/departments", manager, """
            {"name":"Работы","code":"CONSTRUCTION","kind":"CONSTRUCTION"}
            """).andExpect(status().isCreated()), "");
        String foreignReport = value(read(project + "/reports", manager), "/items/0/id");
        read(projectTwo + "/reports/" + foreignReport, manager).andExpect(status().isNotFound());
        read(projectTwo + "/reports", manager).andExpect(jsonPath("$.total").value(0));
        String next = value(read(projectTwo + "/organization", manager), "/memberId");
        String assignment = """
            {"userId":"%s","role":"FOREMAN","departmentId":"%s","supervisorMemberId":"%s"}
            """;
        send(projectTwo + "/members", manager, assignment.formatted(person, UUID.randomUUID(), next)).andExpect(status().isBadRequest());
        send(projectTwo + "/members", manager, assignment.formatted(person, unit, next)).andExpect(status().isCreated());
        MockHttpServletRequestBuilder promote = MockMvcRequestBuilders.put(projectTwo + "/manager")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"userId\":\"" + person + "\",\"role\":\"PROJECT_MANAGER\"}");
        mvc.perform(promote.header("Authorization", admin)).andExpect(status().isNoContent());
        read(projectTwo + "/organization", manager).andExpect(status().isForbidden());
        read(projectTwo + "/organization", foreman).andExpect(jsonPath("$.manageDepartments").value(true));
        read(project + "/organization", foreman).andExpect(jsonPath("$.manageDepartments").value(false));
        read(projectTwo + "/risks", admin).andExpect(status().isForbidden());
    }

    /**
     * Проверяет делегирование полномочий по иерархии и изоляцию данных разных проектов.
     */
    @Test
    void delegationAndProjectIsolation() throws Exception {
        String newcomer = "Bearer " + value(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
            {"email":"new@example.org","password":"ExamplePass123!","firstName":"Иван","lastName":"Тестов"}
            """)).andExpect(status().isCreated()), "/accessToken");
        read(project + "/risks", newcomer).andExpect(status().isForbidden());
        String foreman = login("foreman");
        String brigadier = login("brigadier");
        ResultActions actor = read(PROJECTS, brigadier);
        String body = """
            {"userId":"%s","role":"WORKER","departmentId":"%s","supervisorMemberId":"%s"}
            """.formatted(value(read("/api/v1/users/me", newcomer), "/id"), value(actor, "/items/0/departmentId"), value(actor, "/items/0/memberId"));
        send(project + "/members", login("supply"), body).andExpect(status().isForbidden());
        send(project + "/members", brigadier, body).andExpect(status().isCreated());
        send(project + "/members", foreman, body).andExpect(status().isConflict());
        read(project + "/organization", newcomer).andExpect(status().isOk());
        read(project + "/risks", newcomer).andExpect(status().isOk());
        String create = """
            {"code":"SECOND","name":"Второй","timezone":"UTC","planStartDate":"2026-01-01","planEndDate":"2027-01-01"}
            """;
        send(PROJECTS, manager, create).andExpect(status().isForbidden());
        String second = value(send(PROJECTS, login("admin"), create).andExpect(status().isCreated()), "");
        read(PROJECTS + "/" + second + "/organization", manager).andExpect(status().isForbidden());
    }

    /**
     * Проверяет доступ руководителя к отчётам рабочих, разбиение на страницы и число запросов.
     */
    @Test
    @Order(99)
    void managerReadsAllAuthorsByPageWithinOneProject() throws Exception {
        String worker = login("worker");
        UUID taskId = UUID.fromString(task("W-002"));
        String workerBody = """
            {"reportDate":"2025-12-01","description":"Данные рабочего","taskIds":["%s"]}
            """.formatted(taskId);
        String url = project + "/reports";
        String reportId = value(send(url, worker, workerBody).andExpect(status().isCreated()), "");
        read(url + "/" + reportId, manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.report.editable").value(false));
        read(url + "/" + reportId, login("foreman")).andExpect(status().isForbidden());
        read(url, worker).andExpect(jsonPath("$.total").value(1));
        for (int day = 1; day <= 20; day++) {
            createAnalysisReport("2025-11-%02d".formatted(day), taskId);
        }
        Statistics statistics = context.getBean(EntityManagerFactory.class).unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            ResultActions first = read(url + "?page=0", manager).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(20));
            assertTrue(statistics.getPrepareStatementCount() <= 8, "Запросы отчётов: " + statistics.getPrepareStatementCount());
            ResultActions second = read(url + "?page=1", manager).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(reportId)));
            assertEquals(value(first, "/total"), value(second, "/total"));
            assertFalse(first.andReturn().getResponse().getContentAsString().contains(reportId));
        } finally {
            statistics.setStatisticsEnabled(false);
        }
        read(url + "?page=-1", manager).andExpect(status().isBadRequest());
    }

    /** Проверяет пагинацию задач и комментариев. */
    @Test
    @Order(100)
    void paginationReturnsDisjointPagesAndRejectsInvalidPage() throws Exception {
        String supplyDepartment = value(read(PROJECTS, login("supply")), "/items/0/departmentId");
        for (int index = 0; index < 21; index++) {
            send(project + "/tasks", manager, """
                {"departmentId":"%s","code":"PAGE-%02d","title":"Проверка пагинации",
                 "plannedEnd":"2027-01-01"}
                """.formatted(supplyDepartment, index)).andExpect(status().isCreated());
        }
        ResultActions first = read(project + "/tasks?q=PAGE-&page=0", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].createdAt").isString())
            .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.total").value(21));
        ResultActions second = read(project + "/tasks?q=PAGE-&page=1", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.total").value(21));
        String lastId = value(second, "/items/0/id");
        assertFalse(first.andReturn().getResponse().getContentAsString().contains(lastId));
        read(project + "/tasks?q=PAGE-&page=2", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(0));
        read(project + "/tasks?page=-1", manager).andExpect(status().isBadRequest());
        read(PROJECTS + "?page=-1", manager).andExpect(status().isBadRequest());
        read(PROJECTS + "?q=ZHK-SEVERNY", manager).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));

        String notesPath = project + "/tasks/" + lastId + "/comments";
        for (int index = 0; index < 21; index++) {
            send(notesPath, manager, """
                {"text":"Комментарий","requestId":"%s"}
                """.formatted(UUID.randomUUID()))
                .andExpect(status().isCreated());
        }
        read(notesPath, manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].reportDate").doesNotExist())
            .andExpect(jsonPath("$.items[0].completedVolumeDelta").doesNotExist())
            .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.total").value(21));
        read(notesPath + "?page=1", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.total").value(21));

        UUID userId = UUID.fromString(value(read("/api/v1/users/me", manager), "/id"));
        transactionTemplate.executeWithoutResult(status -> {
            for (int index = 0; index < 21; index++) {
                notificationRepository.save(new UserNotification(userId, "Проверка страницы", NotificationKind.INFO));
            }
        });
        read("/api/v1/notifications", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.unread").value(Matchers.greaterThanOrEqualTo(21)));
        read("/api/v1/notifications?page=1", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(Matchers.greaterThanOrEqualTo(1)));
    }

    /** Проверяет техническую версию строки независимо от открытой формы. */
    private long taskLockVersion(UUID taskId) {
        return ((Number) entityManager.createNativeQuery("select lock_version from tasks where id=?")
            .setParameter(1, taskId).getSingleResult()).longValue();
    }

    /** Проверяет локальную документацию и агрегаты, независимые от пагинации. */
    @Test
    void localDocumentationAndDashboardSummary() throws Exception {
        mvc.perform(get("/docs")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("Контур сроков"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.paths['/api/v1/projects/{id}/tasks/summary']").exists())
            .andExpect(jsonPath("$.components.schemas.TaskView.properties.createdAt").exists())
            .andExpect(jsonPath("$.components.schemas.TaskCommentView.properties.workerCount").doesNotExist())
            .andExpect(jsonPath("$.components.schemas.MemberView.properties.email").exists())
            .andExpect(jsonPath("$.components.schemas.RiskView.properties.createdAt").exists())
            .andExpect(jsonPath("$.components.schemas.RiskView.properties.category").doesNotExist());
        read(project + "/tasks/summary", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.total").isNumber())
            .andExpect(jsonPath("$.statuses").isMap());
        read(project + "/risks/summary", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.analysis.states").isMap());
    }

    /** Пакетное прочтение не изменяет уведомления другого пользователя и безопасно повторяется. */
    @Test
    void seenNotificationsAreScopedAndIdempotent() throws Exception {
        UUID userId = UUID.fromString(value(read("/api/v1/users/me", manager), "/id"));
        UUID otherUserId = UUID.randomUUID();
        UUID visible = notificationRepository.save(new UserNotification(userId, "Видимое", NotificationKind.INFO)).getId();
        UUID hidden = notificationRepository.save(new UserNotification(userId, "За пределами экрана", NotificationKind.INFO)).getId();
        UUID foreign = notificationRepository.save(new UserNotification(otherUserId, "Чужое", NotificationKind.INFO)).getId();
        long before = notificationRepository.countByUserIdAndReadFalse(userId);
        String body = """
            {"ids":["%s","%s"]}
            """.formatted(visible, foreign);
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(MockMvcRequestBuilders.patch("/api/v1/notifications/read")
                    .header("Authorization", manager).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unread").value(before - 1));
        }
        assertTrue(notificationRepository.findById(visible).orElseThrow().isRead());
        assertFalse(notificationRepository.findById(hidden).orElseThrow().isRead());
        assertFalse(notificationRepository.findById(foreign).orElseThrow().isRead());
    }

    /**
     * Выполняет GET-запрос с указанным заголовком авторизации.
     */
    private ResultActions read(String url, String bearer) throws Exception {
        return mvc.perform(get(url).header("Authorization", bearer));
    }

    /**
     * Выполняет POST-запрос с авторизацией и JSON-телом.
     */
    private ResultActions send(String url, String bearer, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", bearer)
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /**
     * Извлекает строковое значение из JSON-ответа по JSON Pointer.
     */
    private String value(ResultActions result, String pointer) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray()).at(pointer).asString();
    }
}
