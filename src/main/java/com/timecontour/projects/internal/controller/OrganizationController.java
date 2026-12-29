package com.timecontour.projects.internal.controller;

import com.timecontour.projects.internal.service.OrganizationService;
import com.timecontour.projects.internal.dto.Organization.*;
import com.timecontour.projects.api.*;
import com.timecontour.identity.api.Person;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationService service;

    @GetMapping
    public List<ProjectView> list(@AuthenticationPrincipal UUID user) {
        return service.list(user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@AuthenticationPrincipal UUID user,
            @Valid @RequestBody Create input) {
        return service.create(user, input);
    }

    @GetMapping("/candidates")
    public List<Person> directory(@AuthenticationPrincipal UUID user,
            @RequestParam(required=false) String q,
            @RequestParam(required=false) Integer page) {
        return service.directory(user, q, page);
    }

    @GetMapping("/{id}/organization")
    public Tree tree(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id) {
        return service.tree(user, id);
    }

    @GetMapping("/{id}/departments")
    public List<Team.Department> units(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id) {
        return service.units(user, id);
    }

    @PostMapping("/{id}/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID addUnit(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @Valid @RequestBody Unit input) {
        return service.addUnit(user, id, input);
    }

    @RequestMapping(path="/{id}/departments/{unit}",method={RequestMethod.PUT,RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID unit,
            @Valid @RequestBody Unit input) {
        service.rename(user, id, unit, input);
    }

    @DeleteMapping("/{id}/departments/{unit}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeUnit(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID unit) {
        service.removeUnit(user, id, unit);
    }

    @GetMapping({"/{id}/candidates","/{id}/member-candidates"})
    public List<Candidate> candidates(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @RequestParam(required=false) String q,
            @RequestParam(required=false) Integer page) {
        return service.candidates(user, id, q, page);
    }

    @GetMapping("/{id}/supervisors")
    public List<UUID> supervisors(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @RequestParam(required=false) Role role,
            @RequestParam(required=false) UUID departmentId) {
        return service.supervisors(user, id, role, departmentId);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID assign(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @Valid @RequestBody Assignment input) {
        return service.assign(user, id, input);
    }

    @RequestMapping(path="/{id}/members/{member}",method={RequestMethod.PUT,RequestMethod.PATCH})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID member,
            @Valid @RequestBody Assignment input) {
        service.change(user, id, member, input);
    }

    @DeleteMapping("/{id}/members/{member}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID member) {
        service.remove(user, id, member);
    }

    @PutMapping("/{id}/manager")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replace(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @Valid @RequestBody Assignment input) {
        service.replace(user, id, input);
    }
}
