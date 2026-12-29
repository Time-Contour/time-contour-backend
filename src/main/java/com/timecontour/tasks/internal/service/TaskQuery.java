package com.timecontour.tasks.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.tasks.internal.mapper.TaskMapper;
import com.timecontour.tasks.internal.dto.TaskView;
import com.timecontour.tasks.internal.dto.TaskView.*;
import com.timecontour.tasks.internal.repository.*;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.shared.Checks;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.timecontour.shared.Checks.*;
import static com.timecontour.projects.api.Role.*;

@Service
@Transactional(readOnly=true)
@RequiredArgsConstructor
public class TaskQuery {
    private final ProjectAccess access;
    private final Tasks tasks;
    private final Comments notes;
    private final Relations edges;
    private final TaskPolicy policy;

    static Pageable page(Integer number) {
        require(number==null || number>=0 && number<100000,"Проверьте номер страницы.");
        return PageRequest.of(number==null?0:number,20);
    }

    public Feed list(UUID user,UUID id,UUID departmentId,String status,String q,Boolean mine,Integer page) {
        var t = access.read(id,user);
        if (departmentId!=null) t.department(departmentId);
        Specification<Task> spec=(root,query,b) -> b.equal(root.get("projectId"),id);
        if (!t.manager() && !t.admin() || Boolean.TRUE.equals(mine)) {
            var allowed=t.members().values().stream().filter(m -> Boolean.TRUE.equals(mine) ?
                    m.equals(t.actor()) : t.owns(m)).map(Team.Member::id).toList();
            spec=spec.and((r,x,b) -> {
                var assigned=r.get("assigneeMemberId").in(allowed);
                if (Boolean.TRUE.equals(mine)) return assigned;
                if (t.role()==DEPARTMENT_HEAD) return b.equal(r.get("departmentId"),t.actor().departmentId());
                if (t.role()==FOREMAN) return b.or(assigned,b.and(b.isNull(r.get("assigneeMemberId")),
                        b.equal(r.get("departmentId"),t.actor().departmentId())));
                return assigned;
            });
        }
        if (departmentId!=null) spec=spec.and((r,x,b) -> b.equal(r.get("departmentId"),departmentId));
        if (status!=null && !status.isBlank()) spec=spec.and((r,x,b) -> b.equal(r.get("status"),status));
        if (q!=null && !q.isBlank()) spec=spec.and((r,x,b) -> b.gt(b.locate(
                b.lower(b.concat(r.get("code"),r.get("title"))),q.strip().toLowerCase(Locale.ROOT)),0));
        var result=tasks.findAll(spec,PageRequest.of(page(page).getPageNumber(),20,Sort.by("plannedEnd","id")));
        return new Feed(result.stream().map(task -> view(t,task)).toList(),result.getTotalElements(),
                t.departments().stream().map(Team.Department::id).filter(t::leads).toList());
    }

    private TaskView view(Team t, Task task) {
        return TaskMapper.of(task,policy.actions(t,task));
    }

    Task readable(Team t, UUID task) {
        var row=tasks.findByProjectIdAndId(t.projectId(),task).orElseThrow(Checks::missing);
        allow(policy.reads(t,row));
        return row;
    }

    public Detail detail(UUID user,UUID id,UUID task) {
        var t=access.read(id,user);
        var row=readable(t,task);
        var ids=edges.touching(List.of(task)).stream()
                .map(e -> task.equals(e.getTaskId()) ? e.getRelatedTaskId():e.getTaskId()).toList();
        var related=tasks.findAllById(ids).stream().filter(n -> id.equals(n.getProjectId()) && policy.reads(t,n))
                .map(n -> view(t,n)).toList();
        var candidates=t.members().values().stream().filter(m -> policy.candidate(t,row,m)).map(Team.Member::id).toList();
        return new Detail(view(t,row),related,candidates);
    }

    public List<Note> comments(UUID user,UUID id,UUID task,Integer page) {
        readable(access.read(id,user),task);
        return notes.findByTaskIdOrderByCreatedAtDescIdDesc(task,page(page)).stream().map(TaskMapper::of).toList();
    }
}
