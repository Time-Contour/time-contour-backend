package com.timecontour;

import org.junit.jupiter.api.BeforeEach;
import com.timecontour.risks.internal.service.*;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.ai.api.RiskAnalysis;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItem;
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
@org.junit.jupiter.api.TestInstance(org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS)
@org.junit.jupiter.api.TestMethodOrder(org.junit.jupiter.api.MethodOrderer.OrderAnnotation.class)
class ProjectRiskFlowTest {
    private static final String PROJECTS = "/api/v1/projects";
    @Autowired private ObjectMapper json;
    @Autowired private Clock clock;
    private MockMvc mvc;
    private String manager;
    private String project;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired FilterChainProxy security) throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        if (manager!=null) return;
        var login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"manager@time-contour.local","password":"DemoPassword!2026"}
                """)).andExpect(status().isOk());
        manager = "Bearer " + value(login, "/accessToken");
        var projects = read(PROJECTS, manager).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ZHK-SEVERNY"));
        project = PROJECTS + "/" + value(projects, "/0/id");
    }

    @Autowired private RiskScheduler scheduler;
    @Autowired private TaskFacade tasks;
    @Autowired private RiskTransactions jobs;
    @Autowired private RiskAnalysis ai;
    @Autowired private TransactionTemplate tx;

    private String login(String login) throws Exception {
        var result=send("/api/v1/auth/login","","""
                {"email":"%s@time-contour.local","password":"DemoPassword!2026"}
                """.formatted(login)).andExpect(status().isOk());
        return "Bearer "+value(result,"/accessToken");
    }

    private String task(String code) throws Exception {
        return value(read(project+"/tasks?q="+code,manager).andExpect(status().isOk()),"/items/0/id");
    }

    @Autowired private com.timecontour.ai.internal.service.chat.AssistantChatService chat;
    @Autowired private org.springframework.context.ApplicationContext context;
    @Autowired private org.springframework.context.ApplicationEventPublisher events;
    @Autowired private jakarta.persistence.EntityManager em;
    @Autowired private com.timecontour.notifications.internal.repository.NotificationRepository notifications;

    @Test
    void localProvidersAndDeferredChatGuard() {
        assertTrue(context.getBeansOfType(com.timecontour.ai.internal.provider.deepseek.DeepSeekChatClient.class).isEmpty());
        var question=new com.timecontour.ai.internal.dto.AssistantChatRequest(java.util.List.of(
                new com.timecontour.ai.internal.dto.ChatTurn("user","План работ")));
        var stream=chat.stream(question);
        assertThrows(IllegalStateException.class,()->tx.execute(s -> chat.stream(question)));
        assertThrows(IllegalStateException.class,()->tx.execute(s -> stream.blockFirst()));
        assertTrue(stream.blockFirst().startsWith("LOCAL_MOCK"));
    }

    @Test
    void organizationQueryCountIsBounded() throws Exception {
        var statistics=context.getBean(jakarta.persistence.EntityManagerFactory.class)
                .unwrap(org.hibernate.SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            read(project+"/organization",manager).andExpect(status().isOk())
                    .andExpect(jsonPath("$.members[*].email").doesNotExist());
            long count=statistics.getPrepareStatementCount();
            assertTrue(count>0 && count<=5,"Organization requested "+count+" statements");
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void productionAdapterRejectsTransactionsAndInvalidJsonWithoutRealHttp() {
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        com.timecontour.ai.internal.provider.deepseek.DeepSeekChatClient stub=(auth,body) -> {
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            String content=calls.incrementAndGet()==1 ? "{\"risks\":[]}" : "{\"unexpected\":[]}";
            return new com.timecontour.ai.internal.provider.deepseek.DeepSeekChatResponse(java.util.List.of(
                    new com.timecontour.ai.internal.provider.deepseek.DeepSeekChoice(
                            new com.timecontour.ai.internal.provider.deepseek.DeepSeekResponseMessage(content))));
        };
        var client=new com.timecontour.ai.internal.provider.deepseek.DeepSeekRiskExplanationProvider(stub,json,"test","test");
        var input=new com.timecontour.ai.api.RiskContext("test",LocalDate.now(),java.util.List.of());
        assertThrows(IllegalStateException.class,()->tx.execute(s -> client.explain(input)));
        assertEquals(0,calls.get());
        assertTrue(client.explain(input).risks().isEmpty());
        assertThrows(IllegalStateException.class,()->client.explain(input));
    }

    @Test
    void eventsAreDeliveredOnceAfterCommit() throws Exception {
        UUID id=UUID.fromString(project.substring(project.lastIndexOf('/')+1));
        UUID user=UUID.fromString(value(read("/api/v1/users/me",manager),"/id"));
        var event=new com.timecontour.projects.api.ProjectMemberAssigned(UUID.randomUUID(),id,UUID.randomUUID(),user,clock.instant());
        long before=notifications.countByUserId(user);
        tx.executeWithoutResult(status -> { events.publishEvent(event); status.setRollbackOnly(); });
        assertEquals(before,notifications.countByUserId(user));
        tx.executeWithoutResult(status -> { events.publishEvent(event); events.publishEvent(event); });
        assertEquals(before+1,notifications.countByUserId(user));
    }

    @Test
    void taskAndRiskFeedsUseBoundedQueries() throws Exception {
        var statistics = em.getEntityManagerFactory().unwrap(org.hibernate.SessionFactory.class).getStatistics();
        statistics.clear();
        read(project + "/tasks", manager).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(org.hamcrest.Matchers.greaterThan(1)));
        assertTrue(statistics.getPrepareStatementCount() <= 7, () -> "Task queries: " + statistics.getPrepareStatementCount());
        var taskId = task("W-002");
        statistics.clear();
        read(project + "/tasks/" + taskId + "/risks?current=true", manager).andExpect(status().isOk());
        assertTrue(statistics.getPrepareStatementCount() <= 10, () -> "Risk queries: " + statistics.getPrepareStatementCount());
    }

    @Test
    void workerCanCommentButNotConfirmVolumeOrAccept() throws Exception {
        var worker=login("worker");
        String url=project+"/tasks/"+task("W-002");
        read(url,worker).andExpect(status().isOk()).andExpect(jsonPath("$.task.actions",hasItem("comment")));
        read(project+"/tasks/"+task("S-001"),worker).andExpect(status().isForbidden());
        read(project+"/candidates",worker).andExpect(status().isForbidden());
        var note="""
                {"text":"Привезли плитку","requestId":"%s"}
                """.formatted(UUID.randomUUID());
        send(url+"/comments",worker,note).andExpect(status().isCreated());
        var shift="""
                {"text":"Уложено","completedVolumeDelta":5,"requestId":"%s"}
                """.formatted(UUID.randomUUID());
        send(url+"/comments",worker,shift).andExpect(status().isForbidden());
        send(url+"/accept",worker,"{}").andExpect(status().isForbidden());
        send(url+"/comments",manager,shift).andExpect(status().isCreated());
        send(url+"/comments",manager,shift).andExpect(status().isCreated());
        read(url,manager).andExpect(jsonPath("$.task.completedVolume").value(5));
        read("/api/v1/notifications",worker).andExpect(jsonPath("$[*].kind",hasItem("success")));
    }

    @Test
    @org.junit.jupiter.api.Order(1)
    void backgroundChecksAreGroupedVersionedAndRejectStaleResults() throws Exception {
        String worker=login("worker");
        var id=UUID.fromString(project.substring(project.lastIndexOf('/')+1));
        var target=task("W-002");
        var anchor=UUID.fromString(task("S-001"));
        var job=jobs.prepare(id,anchor);
        assertEquals(3,job.input().tasks().size());
        assertNull(jobs.prepare(id,anchor));
        assertThrows(RuntimeException.class,() -> tx.execute(s -> ai.analyze(job.input())));
        send(project+"/tasks/"+target+"/comments",worker,"""
                {"text":"Ждём материалы","requestId":"%s"}
                """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        jobs.commit(job,ai.analyze(job.input()));
        read(project+"/risks",worker).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        String preview = project + "/tasks/" + target + "/risks/preview";
        read(preview, worker).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        scheduler.run();
        var feed=read(project+"/risks",worker).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].relatedTasks.affectedTaskIds",hasItem(target)))
                .andExpect(jsonPath("$.analysis.blocked").value(1))
                .andExpect(jsonPath("$.provider").value("LOCAL_MOCK")).andExpect(jsonPath("$.total").value(1));
        read(preview, worker).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(value(feed,"/items/0/id")))
                .andExpect(jsonPath("$[0].evidence").doesNotExist());
        read(preview, login("admin")).andExpect(status().isForbidden());
        assertTrue(tasks.candidates(id).isEmpty());
        scheduler.run();
        assertEquals(value(feed,"/items/0/id"),value(read(project+"/risks",worker),"/items/0/id"));
        send(project+"/tasks/"+target+"/comments",worker,"""
                {"text":"Новости поставки","requestId":"%s"}
                """.formatted(UUID.randomUUID())).andExpect(status().isCreated());
        scheduler.run();
        read(project+"/tasks/"+target+"/risks",worker).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        read(project+"/risks",worker).andExpect(jsonPath("$.total").value(1));
        read(project+"/risks",login("admin")).andExpect(status().isForbidden());
    }

    @Test
    @org.junit.jupiter.api.Order(2)
    void retryKeepsHistoryAndExpiredClaimsAreReplaced() throws Exception {
        var id=UUID.fromString(project.substring(project.lastIndexOf('/')+1));
        var task=UUID.fromString(task("W-002"));
        var before=value(read(project+"/risks",manager),"/items/0/id");
        tx.executeWithoutResult(status -> em.createNativeQuery("update tasks set ai_status='PENDING', ai_next_attempt_at=null where id=?").setParameter(1, task).executeUpdate());
        var old=tasks.claim(id,task);
        assertNotNull(old);
        tx.executeWithoutResult(status -> em.createNativeQuery("update tasks set ai_lease_until=current_timestamp - interval '1' hour where project_id=?").setParameter(1, id).executeUpdate());
        var replacement=tasks.claim(id,task);
        assertNotNull(replacement);
        assertFalse(tasks.complete(old,"invalid"));
        tasks.failed(replacement);
        assertTrue(tasks.candidates(id).isEmpty());
        assertEquals(before,value(read(project+"/risks",manager),"/items/0/id"));
        assertEquals("RETRY",em.createNativeQuery("select ai_status from tasks where id=?").setParameter(1, task).getSingleResult());
    }

    @Test
    void relationCycleAndReverseDuplicate() throws Exception {
        String a=task("S-001"), b=task("W-002"), c=task("W-003");
        String url=project+"/tasks/"+a+"/relations";
        String link="{\"relatedTaskId\":\"%s\"}";
        send(url,manager,link.formatted(a)).andExpect(status().isBadRequest());
        send(url,manager,link.formatted(b)).andExpect(status().isConflict());
        send(url,manager,link.formatted(c)).andExpect(status().isCreated());
        send(project+"/tasks/"+c+"/relations",manager,link.formatted(a)).andExpect(status().isConflict());
        var claim=tasks.claim(UUID.fromString(project.substring(project.lastIndexOf('/')+1)),UUID.fromString(a));
        assertEquals(3,claim.group().size());
        tasks.failed(claim);
    }

    @Test
    @org.junit.jupiter.api.Order(3)
    void parallelProgressAndReviewLifecycle() throws Exception {
        String unit=value(read(PROJECTS,login("brigadier")),"/0/departmentId");
        String created=value(send(project+"/tasks",manager,"""
                {"departmentId":"%s","code":"L-1","title":"Покраска","plannedVolume":10,"unit":"м²",
                "plannedStart":"2026-01-01","plannedEnd":"2026-02-01"}
                """.formatted(unit)).andExpect(status().isCreated()),"");
        String url=project+"/tasks/"+created;
        String note="""
                {"text":"Окрашено","requestId":"%s","completedVolumeDelta":10}
                """.formatted(UUID.randomUUID());
        try (var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var callable=(java.util.concurrent.Callable<String>) () ->
                    value(send(url+"/comments",manager,note).andExpect(status().isCreated()),"");
            var first=pool.submit(callable);
            var second=pool.submit(callable);
            assertEquals(first.get(),second.get());
        }
        read(url,manager).andExpect(jsonPath("$.task.completedVolume").value(10));
        send(url+"/submit",manager,"{}").andExpect(status().isCreated());
        send(url+"/return",manager,"{\"comment\":\"Проверить углы\"}").andExpect(status().isCreated());
        read(url,manager).andExpect(jsonPath("$.task.reviewComment").value("Проверить углы"));
        send(url+"/submit",manager,"{}").andExpect(status().isCreated());
        send(url+"/accept",manager,"{}").andExpect(status().isCreated());
        read(url,manager).andExpect(jsonPath("$.task.status").value("ACCEPTED"));
    }

    @Test
    void adminAppointsAndReplacesManagerWithoutGrantingOperationalAccess() throws Exception {
        String admin=login("admin");
        String leader=value(read("/api/v1/users/me",manager),"/id");
        var foreman=login("foreman");
        String person=value(read("/api/v1/users/me",foreman),"/id");
        String body="""
                {"code":"TEST-ORG","name":"Тест полномочий","timezone":"UTC","planStartDate":"2026-01-01",
                "planEndDate":"2027-01-01","managerId":"%s"}
                """.formatted(leader);
        var projectTwo=PROJECTS+"/"+value(send(PROJECTS,admin,body).andExpect(status().isCreated()),"");
        var unit=value(send(projectTwo+"/departments",manager,"""
                {"name":"Работы","code":"CONSTRUCTION","kind":"CONSTRUCTION"}
                """).andExpect(status().isCreated()),"");
        String next=value(read(projectTwo+"/organization",manager),"/memberId");
        String assignment="""
                {"userId":"%s","role":"FOREMAN","departmentId":"%s","supervisorMemberId":"%s"}
                """;
        send(projectTwo+"/members",manager,assignment.formatted(person,UUID.randomUUID(),next)).andExpect(status().isBadRequest());
        send(projectTwo+"/members",manager,assignment.formatted(person,unit,next)).andExpect(status().isCreated());
        var promote=org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(projectTwo+"/manager")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\""+person+"\",\"role\":\"PROJECT_MANAGER\"}");
        mvc.perform(promote.header("Authorization",admin)).andExpect(status().isNoContent());
        read(projectTwo+"/organization",manager).andExpect(status().isForbidden());
        read(projectTwo+"/organization",foreman).andExpect(jsonPath("$.manageDepartments").value(true));
        read(project+"/organization",foreman).andExpect(jsonPath("$.manageDepartments").value(false));
        read(projectTwo+"/risks",admin).andExpect(status().isForbidden());
    }

    @Test
    void delegationAndProjectIsolation() throws Exception {
        var newcomer="Bearer "+value(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"new@example.org","password":"ExamplePass123!","firstName":"Иван","lastName":"Тестов"}
                """)).andExpect(status().isCreated()),"/accessToken");
        read(project+"/risks",newcomer).andExpect(status().isForbidden());
        var foreman=login("foreman");
        var brigadier=login("brigadier");
        var actor=read(PROJECTS,brigadier);
        var body="""
                {"userId":"%s","role":"WORKER","departmentId":"%s","supervisorMemberId":"%s"}
                """.formatted(value(read("/api/v1/users/me",newcomer),"/id"),value(actor,"/0/departmentId"),value(actor,"/0/memberId"));
        send(project+"/members",login("supply"),body).andExpect(status().isForbidden());
        send(project+"/members",brigadier,body).andExpect(status().isCreated());
        send(project+"/members",foreman,body).andExpect(status().isConflict());
        read(project+"/organization",newcomer).andExpect(status().isOk());
        read(project+"/risks",newcomer).andExpect(status().isOk());
        String create="""
                {"code":"SECOND","name":"Второй","timezone":"UTC","planStartDate":"2026-01-01","planEndDate":"2027-01-01"}
                """;
        send(PROJECTS,manager,create).andExpect(status().isForbidden());
        var second=value(send(PROJECTS,login("admin"),create).andExpect(status().isCreated()),"");
        read(PROJECTS+"/"+second+"/organization",manager).andExpect(status().isForbidden());
    }

    private ResultActions read(String url, String bearer) throws Exception {
        return mvc.perform(get(url).header("Authorization", bearer));
    }

    private ResultActions send(String url, String bearer, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String value(ResultActions result, String pointer) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray()).at(pointer).asString();
    }
}
