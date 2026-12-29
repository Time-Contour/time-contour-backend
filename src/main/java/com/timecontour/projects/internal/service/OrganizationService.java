package com.timecontour.projects.internal.service;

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
     * Checks whether the project code is already in use.
     */
    boolean hasCode(String code);

    /**
     * Returns the resources visible to the requesting user.
     */
    List<ProjectView> list(UUID user);

    /**
     * Creates the requested resource after validating its input and permissions.
     */
    UUID create(UUID user, ProjectCreateRequest input);

    /**
     * Returns departments belonging to the selected project.
     */
    List<TeamDepartment> units(UUID user, UUID id);

    /**
     * Creates a department after validating the project management permissions.
     */
    UUID addUnit(UUID user, UUID id, DepartmentRequest input);

    /**
     * Updates the department's editable fields.
     */
    void rename(UUID user, UUID id, UUID unit, DepartmentRequest input);

    /**
     * Removes a department only if no dependent assignments remain.
     */
    void removeUnit(UUID user, UUID id, UUID unit);

    /**
     * Returns project departments, membership hierarchy and management permissions.
     */
    OrganizationTree tree(UUID user, UUID id);

    /**
     * Searches the user directory for authorized administrators.
     */
    List<Person> directory(UUID user, String q, Integer page);

    /**
     * Returns the eligible candidates subject to the supplied filters.
     */
    List<CandidateView> candidates(UUID user, UUID id, String q, Integer page);

    /**
     * Returns eligible supervisors for the selected department and role.
     */
    List<UUID> supervisors(UUID user, UUID id, Role role, UUID departmentId);

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    UUID assign(UUID user, UUID id, MemberAssignmentRequest input);

    /**
     * Applies the requested change after checking permissions and current state.
     */
    void change(UUID user, UUID id, UUID member, MemberAssignmentRequest input);

    /**
     * Replaces the project manager and preserves permitted reporting relationships.
     */
    void replace(UUID user, UUID id, MemberAssignmentRequest input);

    /**
     * Removes an authorized project member or resource.
     */
    void remove(UUID user, UUID id, UUID member);
}
