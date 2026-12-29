package com.timecontour.tasks.internal.service.impl;

import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.tasks.internal.entity.Task;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

import static com.timecontour.projects.api.Role.*;

@Component
class TaskPolicy {
    /**
     * Checks whether the actor may read the task.
     */
    boolean reads(Team t, Task task) {
        return t.admin() || leads(t, task) || related(t, task);
    }

    /**
     * Checks whether the task belongs to the actor's reporting hierarchy.
     */
    private boolean related(Team t, Task task) {
        UUID id = task.getAssigneeMemberId();
        return id != null && t.owns(t.members().get(id));
    }

    /**
     * Checks whether the actor leads the project or department.
     */
    private boolean leads(Team t, Task task) {
        if (!t.leads(task.getDepartmentId())) {
            return false;
        }
        return t.role() != FOREMAN || task.getAssigneeMemberId() == null || related(t, task);
    }

    /**
     * Checks whether the actor may assign the task.
     */
    boolean canAssign(Team t, Task task) {
        return t.admin() || leads(t, task) || t.role() == BRIGADIER && related(t, task);
    }

    /**
     * Checks whether a member is eligible for the task assignment.
     */
    boolean candidate(Team t, Task task, TeamMember person) {
        return task.getDepartmentId().equals(person.departmentId()) && canAssign(t, task)
            && (t.admin() || t.manager() || t.owns(person))
            && (t.role() != FOREMAN || t.admin() || person.role() == BRIGADIER || person.role() == WORKER)
            && (t.role() != BRIGADIER || t.admin() || person.role() == WORKER);
    }

    /**
     * Computes the task actions available to the current project member.
     */
    Set<String> actions(Team t, Task task) {
        HashSet<String> list = new HashSet<String>();
        UUID d = task.getDepartmentId();
        boolean lead = leads(t, task);
        boolean builder = t.department(d).construction();
        boolean involved = related(t, task);
        if (canAssign(t, task)) {
            list.add("assign");
        }
        if (lead || involved) {
            list.add("comment");
        }
        if (lead && !Set.of("ON_REVIEW", "ACCEPTED").contains(task.getStatus())) {
            list.add("edit");
        }
        if (builder) {
            if (lead && "ON_REVIEW".equals(task.getStatus())) {
                list.add("review");
            }
            if (list.contains("edit") || t.role() == BRIGADIER && involved
                && !Set.of("ON_REVIEW", "ACCEPTED").contains(task.getStatus())) {
                if (task.getCompletedVolume().compareTo(task.getPlannedVolume()) < 0) {
                    list.add("progress");
                } else {
                    list.add("submit");
                }
            }
        } else if (lead || t.role() == DEPARTMENT_MEMBER && involved) {
            list.add("status");
        }
        return list;
    }
}
