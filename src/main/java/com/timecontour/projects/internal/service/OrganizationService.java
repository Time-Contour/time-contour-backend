package com.timecontour.projects.internal.service;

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
import java.time.*;
import java.util.List;
import java.util.UUID;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

public interface OrganizationService {
    /**
     * Проверяет, используется ли код проекта.
     */
    boolean hasCode(String code);

    /**
     * Возвращает ресурсы, доступные текущему пользователю.
     */
    PageResult<ProjectView> list(UUID user, String q, Integer page);

    /** Возвращает карточку доступного проекта. */
    ProjectView project(UUID user, UUID projectId);

    /**
     * Создаёт запрошенный ресурс после проверки данных и полномочий.
     */
    UUID create(UUID user, ProjectCreateRequest input);

    /**
     * Возвращает отделы выбранного проекта.
     */
    PageResult<TeamDepartment> units(UUID user, UUID id, Integer page);

    /**
     * Создаёт отдел после проверки полномочий управления проектом.
     */
    UUID addUnit(UUID user, UUID id, DepartmentRequest input);

    /**
     * Обновляет редактируемые поля отдела.
     */
    void rename(UUID user, UUID id, UUID unit, DepartmentRequest input);

    /**
     * Удаляет отдел только при отсутствии зависимых назначений.
     */
    void removeUnit(UUID user, UUID id, UUID unit);

    /**
     * Возвращает отделы проекта, иерархию участников и полномочия управления.
     */
    OrganizationTree tree(UUID user, UUID id);

    /**
     * Выполняет поиск пользователей для уполномоченных администраторов.
     */
    PageResult<Person> directory(UUID user, String q, Integer page);

    /**
     * Возвращает подходящих кандидатов с учётом заданных фильтров.
     */
    PageResult<CandidateView> candidates(UUID user, UUID id, String q, Integer page);

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    List<UUID> supervisors(UUID user, UUID id, Role role, UUID departmentId);

    /**
     * Назначает участника или исполнителя на указанный ресурс проекта с проверкой полномочий.
     */
    UUID assign(UUID user, UUID id, MemberAssignmentRequest input);

    /**
     * Применяет запрошенное изменение после проверки полномочий и текущего состояния.
     */
    void change(UUID user, UUID id, UUID member, MemberAssignmentRequest input);

    /**
     * Заменяет руководителя проекта и сохраняет допустимые связи подчинённости.
     */
    void replace(UUID user, UUID id, MemberAssignmentRequest input);

    /**
     * Удаляет участника или ресурс проекта после проверки полномочий.
     */
    void remove(UUID user, UUID id, UUID member);
}
