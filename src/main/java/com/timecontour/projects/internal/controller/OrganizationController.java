package com.timecontour.projects.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.shared.PageResult;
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

@Tag(name = "Проекты и участники")
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationService organizationService;

    /**
     * Возвращает страницу доступных пользователю проектов с поиском по коду или названию.
     */
    @Operation(summary = "Возвращает страницу доступных пользователю проектов с поиском по коду или названию")
    @GetMapping
    public PageResult<ProjectView> list(@Parameter(hidden = true) @AuthenticationPrincipal UUID user, @RequestParam(required = false) String q,
                                        @RequestParam(required = false) Integer page) {
        return organizationService.list(user, q, page);
    }

    /**
     * Возвращает доступный пользователю проект.
     */
    @Operation(summary = "Возвращает доступный пользователю проект")
    @GetMapping("/{id}")
    public ProjectView project(@Parameter(hidden = true) @AuthenticationPrincipal UUID user, @PathVariable UUID id) {
        return organizationService.project(user, id);
    }

    /**
     * Создаёт проект с назначенным руководителем; операция доступна системному администратору.
     */
    @Operation(summary = "Создаёт проект с назначенным руководителем; операция доступна системному администратору")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @Valid @RequestBody ProjectCreateRequest input) {
        return organizationService.create(user, input);
    }

    /**
     * Выполняет поиск пользователей для уполномоченных администраторов.
     */
    @Operation(summary = "Выполняет поиск пользователей для уполномоченных администраторов")
    @GetMapping("/candidates")
    public PageResult<Person> directory(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) Integer page) {
        return organizationService.directory(user, q, page);
    }

    /**
     * Возвращает отделы проекта, иерархию участников и полномочия управления.
     */
    @Operation(summary = "Возвращает отделы проекта, иерархию участников и полномочия управления")
    @GetMapping("/{id}/organization")
    public OrganizationTree tree(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                 @PathVariable UUID id) {
        return organizationService.tree(user, id);
    }

    /**
     * Возвращает отделы выбранного проекта.
     */
    @Operation(summary = "Возвращает отделы выбранного проекта")
    @GetMapping("/{id}/departments")
    public PageResult<TeamDepartment> units(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                            @PathVariable UUID id, @RequestParam(required = false) Integer page) {
        return organizationService.units(user, id, page);
    }

    /**
     * Создаёт отдел после проверки полномочий управления проектом.
     */
    @Operation(summary = "Создаёт отдел после проверки полномочий управления проектом")
    @PostMapping("/{id}/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID addUnit(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody DepartmentRequest input) {
        return organizationService.addUnit(user, id, input);
    }

    /**
     * Обновляет редактируемые поля отдела.
     */
    @RequestMapping(path = "/{id}/departments/{unit}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID unit,
                       @Valid @RequestBody DepartmentRequest input) {
        organizationService.rename(user, id, unit, input);
    }

    /**
     * Удаляет отдел только при отсутствии зависимых назначений.
     */
    @Operation(summary = "Обновляет редактируемые поля отдела")
    @DeleteMapping("/{id}/departments/{unit}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeUnit(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                           @PathVariable UUID id,
                           @PathVariable UUID unit) {
        organizationService.removeUnit(user, id, unit);
    }

    /**
     * Возвращает страницу кандидатов для участия в проекте с отметкой уже назначенных пользователей.
     */
    @Operation(summary = "Возвращает страницу кандидатов для участия в проекте с отметкой уже назначенных пользователей")
    @GetMapping({"/{id}/candidates", "/{id}/member-candidates"})
    public PageResult<CandidateView> candidates(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                                @PathVariable UUID id,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(required = false) Integer page) {
        return organizationService.candidates(user, id, q, page);
    }

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    @Operation(summary = "Возвращает допустимых руководителей для выбранного отдела и роли")
    @GetMapping("/{id}/supervisors")
    public List<UUID> supervisors(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                                  @PathVariable UUID id,
                                  @RequestParam(required = false) Role role,
                                  @RequestParam(required = false) UUID departmentId) {
        return organizationService.supervisors(user, id, role, departmentId);
    }

    /**
     * Добавляет участника в проект с проверкой допустимой роли, отдела и руководителя.
     */
    @Operation(summary = "Добавляет участника в проект с проверкой допустимой роли, отдела и руководителя")
    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID assign(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @Valid @RequestBody MemberAssignmentRequest input) {
        return organizationService.assign(user, id, input);
    }

    /**
     * Изменяет назначение участника проекта после проверки полномочий, роли, отдела и зависимых назначений.
     */
    @RequestMapping(path = "/{id}/members/{member}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID member,
                       @Valid @RequestBody MemberAssignmentRequest input) {
        organizationService.change(user, id, member, input);
    }

    /**
     * Удаляет участника из проекта, если его назначение не связано с зависимыми данными.
     */
    @Operation(summary = "Изменяет назначение участника проекта после проверки полномочий, роли, отдела и зависимых назначений")
    @DeleteMapping("/{id}/members/{member}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID member) {
        organizationService.remove(user, id, member);
    }

    /**
     * Заменяет руководителя проекта и сохраняет допустимые связи подчинённости.
     */
    @Operation(summary = "Заменяет руководителя проекта и сохраняет допустимые связи подчинённости")
    @PutMapping("/{id}/manager")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replace(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody MemberAssignmentRequest input) {
        organizationService.replace(user, id, input);
    }
}
