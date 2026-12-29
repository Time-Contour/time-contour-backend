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
     * Returns the resources visible to the requesting user.
     */
    @GetMapping
    public List<ProjectView> list(@AuthenticationPrincipal UUID user) {
        return service.list(user);
    }

    /**
     * Creates the requested resource after validating its input and permissions.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
                       @Valid @RequestBody ProjectCreateRequest input) {
        return service.create(user, input);
    }

    /**
     * Searches the user directory for authorized administrators.
     */
    @GetMapping("/candidates")
    public List<Person> directory(@AuthenticationPrincipal UUID user,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) Integer page) {
        return service.directory(user, q, page);
    }

    /**
     * Returns project departments, membership hierarchy and management permissions.
     */
    @GetMapping("/{id}/organization")
    public OrganizationTree tree(@AuthenticationPrincipal UUID user,
                                 @PathVariable UUID id) {
        return service.tree(user, id);
    }

    /**
     * Returns departments belonging to the selected project.
     */
    @GetMapping("/{id}/departments")
    public List<TeamDepartment> units(@AuthenticationPrincipal UUID user,
                                      @PathVariable UUID id) {
        return service.units(user, id);
    }

    /**
     * Creates a department after validating the project management permissions.
     */
    @PostMapping("/{id}/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID addUnit(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody DepartmentRequest input) {
        return service.addUnit(user, id, input);
    }

    /**
     * Updates the department's editable fields.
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
     * Removes a department only if no dependent assignments remain.
     */
    @DeleteMapping("/{id}/departments/{unit}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeUnit(@AuthenticationPrincipal UUID user,
                           @PathVariable UUID id,
                           @PathVariable UUID unit) {
        service.removeUnit(user, id, unit);
    }

    /**
     * Returns the eligible candidates subject to the supplied filters.
     */
    @GetMapping({"/{id}/candidates", "/{id}/member-candidates"})
    public List<CandidateView> candidates(@AuthenticationPrincipal UUID user,
                                          @PathVariable UUID id,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(required = false) Integer page) {
        return service.candidates(user, id, q, page);
    }

    /**
     * Returns eligible supervisors for the selected department and role.
     */
    @GetMapping("/{id}/supervisors")
    public List<UUID> supervisors(@AuthenticationPrincipal UUID user,
                                  @PathVariable UUID id,
                                  @RequestParam(required = false) Role role,
                                  @RequestParam(required = false) UUID departmentId) {
        return service.supervisors(user, id, role, departmentId);
    }

    /**
     * Assigns an authorized member or assignee to the supplied project resource.
     */
    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID assign(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @Valid @RequestBody MemberAssignmentRequest input) {
        return service.assign(user, id, input);
    }

    /**
     * Applies the requested change after checking permissions and current state.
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
     * Removes an authorized project member or resource.
     */
    @DeleteMapping("/{id}/members/{member}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID member) {
        service.remove(user, id, member);
    }

    /**
     * Replaces the project manager and preserves permitted reporting relationships.
     */
    @PutMapping("/{id}/manager")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replace(@AuthenticationPrincipal UUID user,
                        @PathVariable UUID id,
                        @Valid @RequestBody MemberAssignmentRequest input) {
        service.replace(user, id, input);
    }
}
