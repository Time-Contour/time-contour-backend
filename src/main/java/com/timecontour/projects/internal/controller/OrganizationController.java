package com.timecontour.projects.internal.controller;

import com.timecontour.identity.api.Person;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.internal.dto.CandidateView;
import com.timecontour.projects.internal.dto.DepartmentRequest;
import com.timecontour.projects.internal.dto.MemberAssignmentRequest;
import com.timecontour.projects.internal.dto.OrganizationTree;
import com.timecontour.projects.internal.dto.ProjectCreateRequest;
import com.timecontour.projects.internal.dto.ProjectView;
import com.timecontour.projects.internal.service.OrganizationService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationService service;

    /**
     * Возвращает ресурсы, доступные текущему пользователю.
     */
    @GetMapping
    public List<ProjectView> list(@AuthenticationPrincipal UUID user) {
        return service.list(user);
    }

    /**
     * Создаёт запрошенный ресурс после проверки данных и полномочий.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
                       @Valid @RequestBody ProjectCreateRequest input) {
        return service.create(user, input);
    }

    /**
     * Выполняет поиск пользователей для уполномоченных администраторов.
     */
    @GetMapping("/candidates")
    public List<Person> directory(@AuthenticationPrincipal UUID user,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) Integer page) {
        return service.directory(user, q, page);
    }

    /**
     * Возвращает отделы проекта, иерархию участников и полномочия управления.
     */
    @GetMapping("/{id}/organization")
    public OrganizationTree tree(@AuthenticationPrincipal UUID user,
                                 @PathVariable UUID id) {
        return service.tree(user, id);
    }

    /**
     * Возвращает отделы выбранного проекта.
     */
    @GetMapping("/{id}/departments")
    public List<TeamDepartment> units(@AuthenticationPrincipal UUID user,
                                      @PathVariable UUID id) {
        return service.units(user, id);
    }

    /**
     * Создаёт отдел после проверки полномочий управления проектом.
     */
    @PostMapping("/{id}/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID addUnit(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody DepartmentRequest input) {
        return service.addUnit(user, id, input);
    }

    /**
     * Обновляет редактируемые поля отдела.
     */
    @RequestMapping(path = "/{id}/departments/{unit}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID unit,
                       @Valid @RequestBody DepartmentRequest input) {
        service.rename(user, id, unit, input);
    }

    /**
     * Удаляет отдел только при отсутствии зависимых назначений.
     */
    @DeleteMapping("/{id}/departments/{unit}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeUnit(@AuthenticationPrincipal UUID user,
                           @PathVariable UUID id,
                           @PathVariable UUID unit) {
        service.removeUnit(user, id, unit);
    }

    /**
     * Возвращает подходящих кандидатов с учётом заданных фильтров.
     */
    @GetMapping({"/{id}/candidates", "/{id}/member-candidates"})
    public List<CandidateView> candidates(@AuthenticationPrincipal UUID user,
                                          @PathVariable UUID id,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(required = false) Integer page) {
        return service.candidates(user, id, q, page);
    }

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    @GetMapping("/{id}/supervisors")
    public List<UUID> supervisors(@AuthenticationPrincipal UUID user,
                                  @PathVariable UUID id,
                                  @RequestParam(required = false) Role role,
                                  @RequestParam(required = false) UUID departmentId) {
        return service.supervisors(user, id, role, departmentId);
    }

    /**
     * Назначает участника или исполнителя на указанный ресурс проекта с проверкой полномочий.
     */
    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID assign(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @Valid @RequestBody MemberAssignmentRequest input) {
        return service.assign(user, id, input);
    }

    /**
     * Применяет запрошенное изменение после проверки полномочий и текущего состояния.
     */
    @RequestMapping(path = "/{id}/members/{member}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID member,
                       @Valid @RequestBody MemberAssignmentRequest input) {
        service.change(user, id, member, input);
    }

    /**
     * Удаляет участника или ресурс проекта после проверки полномочий.
     */
    @DeleteMapping("/{id}/members/{member}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID member) {
        service.remove(user, id, member);
    }

    /**
     * Заменяет руководителя проекта и сохраняет допустимые связи подчинённости.
     */
    @PutMapping("/{id}/manager")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replace(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody MemberAssignmentRequest input) {
        service.replace(user, id, input);
    }
}
