package com.timecontour;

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
import com.timecontour.risks.internal.dto.ShiftReportRiskJob;
import com.timecontour.reports.api.ShiftReportAnalysis;
import com.timecontour.risks.internal.service.*;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.dto.TaskClaim;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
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
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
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

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired FilterChainProxy security) throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        if (manager != null) return;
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

    private String login(String login) throws Exception {
        ResultActions result = send("/api/v1/auth/login", "", """
            {"email":"%s@time-contour.local","password":"DemoPassword!2026"}
            """.formatted(login)).andExpect(status().isOk());
        return "Bearer " + value(result, "/accessToken");
    }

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

    @Test
    void organizationQueryCountIsBounded() throws Exception {
        Statistics statistics = context.getBean(EntityManagerFactory.class)
            .unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            read(project + "/organization", manager).andExpect(status().isOk())
                .andExpect(jsonPath("$.members[*].email").doesNotExist());
            long count = statistics.getPrepareStatementCount();
            assertTrue(count > 0 && count <= 5, "Organization requested " + count + " statements");
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void productionAdapterRejectsTransactionsAndInvalidJsonWithoutRealHttp() {
        AtomicInteger calls = new AtomicInteger();
        DeepSeekChatClient stub = (auth, body) -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            String content = calls.incrementAndGet() == 1 ? "{\"risks\":[]}" : "{\"unexpected\":[]}";
            return new DeepSeekChatResponse(List.of(
                new DeepSeekChoice(
                    new DeepSeekResponseMessage(content))));
        };
        DeepSeekRiskExplanationProvider client = new DeepSeekRiskExplanationProvider(stub, objectMapper, "test", "test", new RiskModelProperties(0.1, 4000));
        RiskContext input = new RiskContext("test", LocalDate.now(), List.of());
        assertThrows(IllegalStateException.class, () -> transactionTemplate.execute(s -> client.explain(input)));
        assertEquals(0, calls.get());
        assertTrue(client.explain(input).risks().isEmpty());
        assertThrows(IllegalStateException.class, () -> client.explain(input));
    }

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

    @Test
    @Order(1)
    void backgroundChecksAreGroupedVersionedAndRejectStaleResults() throws Exception {
        String worker = login("worker");
        UUID id = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        String target = task("W-002");
        UUID anchor = UUID.fromString(task("S-001"));
        RiskJob job = riskTransactions.prepare(id, anchor);
        assertEquals(3, job.input().tasks().size());
        assertNull(riskTransactions.prepare(id, anchor));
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
        assertTrue(taskFacade.candidates(id).isEmpty());
        riskScheduler.run();
        assertEquals(value(feed, "/items/0/id"), value(read(project + "/risks", worker), "/items/0/id"));
        send(project + "/tasks/" + target + "/comments", worker, """
            {"text":"Новости поставки","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        riskScheduler.run();
        read(project + "/tasks/" + target + "/risks", worker).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        read(project + "/risks", worker).andExpect(jsonPath("$.total").value(1));
        read(project + "/risks", login("admin")).andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    void retryKeepsHistoryAndExpiredClaimsAreReplaced() throws Exception {
        UUID id = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID task = UUID.fromString(task("W-002"));
        String before = value(read(project + "/risks", manager), "/items/0/id");
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("update tasks set ai_analysis_status='PENDING', ai_next_attempt_at=null where id=?").setParameter(1, task).executeUpdate());
        TaskClaim old = taskFacade.claim(id, task);
        assertNotNull(old);
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("update tasks set ai_lease_until=current_timestamp - interval '1' hour where project_id=?").setParameter(1, id).executeUpdate());
        TaskClaim replacement = taskFacade.claim(id, task);
        assertNotNull(replacement);
        assertFalse(taskFacade.complete(old, "invalid"));
        taskFacade.failed(replacement);
        assertTrue(taskFacade.candidates(id).isEmpty());
        assertEquals(before, value(read(project + "/risks", manager), "/items/0/id"));
        assertEquals("RETRY", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?").setParameter(1, task).getSingleResult());
    }

    @Test
    void relationCycleAndReverseDuplicate() throws Exception {
        String a = task("S-001"), b = task("W-002"), c = task("W-003");
        String url = project + "/tasks/" + a + "/relations";
        String link = "{\"relatedTaskId\":\"%s\"}";
        send(url, manager, link.formatted(a)).andExpect(status().isBadRequest());
        send(url, manager, link.formatted(b)).andExpect(status().isConflict());
        send(url, manager, link.formatted(c)).andExpect(status().isCreated());
        send(project + "/tasks/" + c + "/relations", manager, link.formatted(a)).andExpect(status().isConflict());
        TaskClaim claim = taskFacade.claim(UUID.fromString(project.substring(project.lastIndexOf('/') + 1)), UUID.fromString(a));
        assertEquals(3, claim.snapshots().size());
        taskFacade.failed(claim);
    }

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

    @Test
    @Order(4)
    void failedTaskIsContextOnlyAndResetsAfterActualChange() throws Exception {
        UUID projectId = UUID.fromString(project.substring(project.lastIndexOf('/') + 1));
        UUID failedTaskId = UUID.fromString(task("W-002"));
        UUID linkedTaskId = UUID.fromString(task("S-001"));
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='PENDING', ai_attempts=0, ai_next_attempt_at=null,
              ai_claim_token=null, ai_lease_until=null where id in (?,?)
            """).setParameter(1, failedTaskId).setParameter(2, linkedTaskId).executeUpdate());
        for (int attempt = 1; attempt <= 3; attempt++) {
            TaskClaim claim = taskFacade.claim(projectId, failedTaskId);
            assertNotNull(claim);
            taskFacade.failed(claim);
            if (attempt < 3) {
                transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
                    update tasks set ai_next_attempt_at=current_timestamp - interval '1' hour where id=?
                    """).setParameter(1, failedTaskId).executeUpdate());
            }
        }
        assertEquals("FAILED", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult());
        assertFalse(taskFacade.candidates(projectId).contains(failedTaskId));
        assertNull(taskFacade.claim(projectId, failedTaskId));
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='PENDING',ai_attempts=0,ai_next_attempt_at=null where id=?
            """).setParameter(1, linkedTaskId).executeUpdate());
        TaskClaim claim = taskFacade.claim(projectId, linkedTaskId);
        assertNotNull(claim);
        assertTrue(claim.snapshots().stream().anyMatch(snapshot -> snapshot.id().equals(failedTaskId)));
        assertFalse(claim.reservedTaskIds().contains(failedTaskId));
        assertTrue(taskFacade.complete(claim, "verified"));
        assertEquals("FAILED", entityManager.createNativeQuery("select ai_analysis_status from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult());
        send(project + "/tasks/" + failedTaskId + "/comments", manager, """
            {"text":"Изменились условия","requestId":"%s"}
            """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        assertTrue(taskFacade.candidates(projectId).contains(failedTaskId));
        assertEquals(0, ((Number) entityManager.createNativeQuery("select ai_attempts from tasks where id=?")
            .setParameter(1, failedTaskId).getSingleResult()).intValue());
    }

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
        read(reportUrl, manager).andExpect(status().isOk()).andExpect(jsonPath("$.tasks[0].id").value(taskId));
        read(reportUrl, login("supply")).andExpect(status().isForbidden());
        read(reportUrl, worker).andExpect(status().isForbidden());
        read(project + "/reports", manager).andExpect(jsonPath("$.items[0].id").value(reportId));
        read(project + "/reports", login("supply")).andExpect(jsonPath("$.total").value(0));

        // Связанная задача уже проверена, но должна попадать в контекст отчёта.
        transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
            update tasks set ai_analysis_status='ANALYZED',ai_attempts=0,ai_next_attempt_at=null where id=?
            """).setParameter(1, UUID.fromString(taskId)).executeUpdate());
        ShiftReportRiskJob job = riskTransactions.prepareReport(projectId, UUID.fromString(reportId));
        assertNotNull(job);
        assertEquals(UUID.fromString(taskId), job.input().tasks().getFirst().id());
        assertNotNull(job.input().shiftReport());
        String version = value(read(reportUrl, foreman), "/report/version");
        String update = """
            {"reportDate":"2026-01-01","description":"Уточнили результаты смены","taskIds":["%s"],"version":%s}
            """.formatted(taskId, version);
        mvc.perform(MockMvcRequestBuilders.put(reportUrl).header("Authorization", manager)
            .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.put(reportUrl).header("Authorization", foreman)
            .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isNoContent());
        riskTransactions.commitReport(job, riskAnalysis.analyze(job.input()));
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
            update shift_reports set ai_status='PENDING', ai_attempts=0, ai_next_attempt_at=null where id=?
            """).setParameter(1, reportUuid).executeUpdate());
        for (int attempt = 1; attempt <= 3; attempt++) {
            ShiftReportRiskJob failedJob = riskTransactions.prepareReport(projectId, reportUuid);
            assertNotNull(failedJob);
            assertEquals(10, failedJob.input().tasks().getFirst().comments().size());
            context.getBean(ShiftReportAnalysis.class).failed(failedJob.claim());
            transactionTemplate.executeWithoutResult(status -> entityManager.createNativeQuery("""
                update shift_reports set ai_next_attempt_at=current_timestamp - interval '1' hour where id=?
                """).setParameter(1, reportUuid).executeUpdate());
        }
        read(reportUrl, foreman).andExpect(jsonPath("$.report.aiStatus").value("FAILED"));
        assertNull(riskTransactions.prepareReport(projectId, reportUuid));
    }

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
            .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.total").value(21));
        read(notesPath + "?page=1", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.total").value(21));

        UUID userId = UUID.fromString(value(read("/api/v1/users/me", manager), "/id"));
        transactionTemplate.executeWithoutResult(status -> {
            for (int index = 0; index < 21; index++) {
                notificationRepository.save(new UserNotification(userId, "Проверка страницы", "info"));
            }
        });
        read("/api/v1/notifications", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.unread").value(Matchers.greaterThanOrEqualTo(21)));
        read("/api/v1/notifications?page=1", manager).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(Matchers.greaterThanOrEqualTo(1)));
    }

    private ResultActions read(String url, String bearer) throws Exception {
        return mvc.perform(get(url).header("Authorization", bearer));
    }

    private ResultActions send(String url, String bearer, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", bearer)
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String value(ResultActions result, String pointer) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray()).at(pointer).asString();
    }
}
