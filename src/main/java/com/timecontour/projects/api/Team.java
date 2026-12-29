package com.timecontour.projects.api;

import java.util.*;
import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public record Team(UUID projectId, String name, String timezone, List<Department> departments,
                   Map<UUID, Member> members, Member actor, boolean admin) {
    public record Member(UUID id, UUID userId, Role role, UUID departmentId, UUID supervisorMemberId) {}
    public record Department(UUID id, String code, String name, String kind) {
        public boolean construction() { return "CONSTRUCTION".equals(kind); }
    }
    public Department department(UUID id) {
        return departments.stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Выберите отдел этого проекта."));
    }
    public Member member(UUID id) {
        require(id != null && members.containsKey(id), "Выберите участника этого проекта.");
        return members.get(id);
    }
    public Role role() { return actor == null ? null : actor.role(); }
    public boolean manager() { return role() == PROJECT_MANAGER; }

    public boolean owns(Member target) {
        if (target == null || actor == null) return false;
        for (int i = 0; i < 4 && target != null; i++) {
            if (actor.id().equals(target.id())) return true;
            if (target.supervisorMemberId() == null) return false;
            target = members.get(target.supervisorMemberId());
        }
        return false;
    }

    public boolean leads(UUID departmentId) {
        return manager() || ((role() == FOREMAN || role() == DEPARTMENT_HEAD)
                && departmentId.equals(actor.departmentId()));
    }
}
