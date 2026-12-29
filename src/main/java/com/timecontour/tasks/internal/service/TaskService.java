package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.tasks.api.TaskAssigned;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.dto.TaskInput.*;
import com.timecontour.tasks.internal.domain.*;
import com.timecontour.tasks.internal.repository.*;
import com.timecontour.shared.Checks;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.timecontour.shared.Checks.*;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskService {
    private final ProjectAccess access;
    private final TaskQuery query;
    private final TaskPolicy policy;
    private final Tasks tasks;
    private final Comments notes;
    private final Relations edges;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @EventListener
    public void checkTransfer(BeforeTransfer event) {
        conflict(event.memberId()!=null ? !tasks.existsByAssigneeMemberId(event.memberId())
                : !tasks.existsByDepartmentId(event.departmentId()),"Сначала переназначьте задачи.");
    }

    private Task authorize(Team t, UUID task, String action) {
        var row=query.readable(t,task);
        allow(policy.actions(t,row).contains(action));
        return row;
    }

    private void checkVersion(Task row, Long version) {
        conflict(version!=null && version==row.getVersion(),"Задача изменилась. Обновите страницу.");
    }

    @Transactional
    public UUID create(UUID user, UUID id, TaskInput input) {
        var t=access.write(id,user);
        allow(t.leads(input.departmentId()));
        var row=new Task(id,clock.instant());
        row.plan(input,t.department(input.departmentId()).construction(),clock.instant(),ZoneId.of(t.timezone()));
        tasks.save(row);
        assign(t,row,input.assigneeMemberId());
        if (input.relatedIds()!=null) for (var link:input.relatedIds()) connect(t,row,link,true);
        return row.getId();
    }

    public void update(UUID user, UUID id, UUID task, TaskInput input) {
        var t=access.write(id,user);
        var row=authorize(t,task,"edit");
        checkVersion(row,input.version());
        allow(t.leads(input.departmentId()));
        boolean construction=t.department(input.departmentId()).construction();
        require(t.department(row.getDepartmentId()).construction()==construction,"Типы отделов не совпадают.");
        row.plan(input,construction,clock.instant(),ZoneId.of(t.timezone()));
        assign(t,row,input.assigneeMemberId());
    }

    public void delete(UUID user, UUID id, UUID task) {
        var t=access.write(id,user);
        var row=authorize(t,task,"edit");
        conflict(edges.touching(List.of(task)).isEmpty() && !notes.existsByTaskId(task),
                "Сохраните историю. У задачи есть связи или комментарии.");
        tasks.delete(row);
    }

    public void assign(UUID user,UUID id,UUID task,Assign input) {
        var t=access.write(id,user);
        var row=authorize(t,task,"assign");
        checkVersion(row,input.version());
        allow(input.assigneeMemberId()!=null || t.admin() || t.leads(row.getDepartmentId()));
        assign(t,row,input.assigneeMemberId());
    }

    private void assign(Team t,Task row,UUID member) {
        if (member!=null && !Objects.equals(member,row.getAssigneeMemberId())) {
            allow(policy.candidate(t,row,t.member(member)));
        } else if (member!=null) {
            require(row.getDepartmentId().equals(t.member(member).departmentId()),"Исполнитель из другого отдела.");
        }
        if (Objects.equals(member,row.getAssigneeMemberId())) return;
        row.assign(member,clock.instant());
        if (member!=null) events.publishEvent(new TaskAssigned(UUID.randomUUID(),t.projectId(),
                row.getId(),t.member(member).userId(),clock.instant()));
    }

    private static boolean same(java.math.BigDecimal left, java.math.BigDecimal right) {
        return left==null ? right==null : right!=null && left.compareTo(right)==0;
    }

    public UUID comment(UUID user,UUID id,UUID task,Comment input) {
        var t=access.write(id,user);
        var row=authorize(t,task,"comment");
        UUID key=UUID.nameUUIDFromBytes((user+":"+task+":"+input.requestId()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var previous=notes.findById(key);
        if (previous.isPresent()) {
            var c=previous.get();
            conflict(c.getTaskId().equals(task) && c.getAuthorUserId().equals(user) && c.getText().equals(input.text().strip())
                    && Objects.equals(c.getWorkerCount(),input.workerCount())
                    && Objects.equals(c.getDowntimeReason(),input.downtimeReason())
                    && (input.reportDate()==null || input.reportDate().equals(c.getReportDate()))
                    && same(c.getCompletedVolumeDelta(),input.completedVolumeDelta())
                    && same(c.getDowntimeHours(),input.downtimeHours()),"Этот запрос уже выполнен с другими данными.");
            return key;
        }
        LocalDate date=input.reportDate();
        if (input.completedVolumeDelta()!=null) {
            allow(policy.actions(t,row).contains("progress"));
            LocalDate today=LocalDate.now(clock.withZone(ZoneId.of(t.timezone())));
            if (date==null) date=today;
            require(!date.isAfter(today),"Дата смены в будущем.");
            row.recordProgress(input.completedVolumeDelta(),date,clock.instant());
        } else {
            require(date==null && input.workerCount()==null && input.downtimeHours()==null && input.downtimeReason()==null,
                    "Для данных смены укажите объём.");
            row.changed(clock.instant());
        }
        notes.save(new TaskComment(key,task,user,input,clock.instant(),date));
        return key;
    }

    public void link(UUID user,UUID id,UUID task,Relation input) {
        var t=access.write(id,user);
        connect(t,authorize(t,task,"edit"),input.relatedTaskId(),true);
    }

    public void unlink(UUID user,UUID id,UUID task,UUID other) {
        var t=access.write(id,user);
        connect(t,authorize(t,task,"edit"),other,false);
    }

    private void connect(Team t,Task row,UUID other,boolean add) {
        require(!row.getId().equals(other),"Задача не может ссылаться на себя.");
        var target=query.readable(t,other);
        var edge=new TaskRelation(row.getId(),other);
        var prev=edges.findByTaskIdAndRelatedTaskId(edge.getTaskId(),edge.getRelatedTaskId());
        if (add) {
            conflict(prev.isEmpty(),"Связь уже существует.");
            edges.save(edge);
        } else edges.delete(prev.orElseThrow(Checks::missing));
        row.changed(clock.instant());
        target.changed(clock.instant());
    }

    public void status(UUID user,UUID id,UUID task,StatusChange input) {
        var t=access.write(id,user);
        var row=authorize(t,task,"status");
        checkVersion(row,input.version());
        row.ordinaryStatus(input.status(),input.blockedReason(),input.expectedCompletionDate(),clock.instant(),ZoneId.of(t.timezone()));
    }

    public void submit(UUID user,UUID id,UUID task) {
        authorize(access.write(id,user),task,"submit").review("submit",null,clock.instant());
    }

    public void accept(UUID user,UUID id,UUID task) {
        authorize(access.write(id,user),task,"review").review("accept",null,clock.instant());
    }

    public void revise(UUID user,UUID id,UUID task,Review input) {
        authorize(access.write(id,user),task,"review").review("return",input.comment(),clock.instant());
    }
}
