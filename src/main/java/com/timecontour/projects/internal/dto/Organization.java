package com.timecontour.projects.internal.dto;

import com.timecontour.projects.api.*;
import com.timecontour.identity.api.Person;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;

public final class Organization {
    public record Create(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=200) String name,
                         @NotNull LocalDate planStartDate, @NotNull LocalDate planEndDate,
                         @NotBlank @Size(max=80) String timezone, UUID managerId,
                         @Size(max=255) String location, @Size(max=1000) String description) {}
    public record Unit(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=160) String name,
                       @NotNull @Pattern(regexp="CONSTRUCTION|OTHER") String kind) {}
    public record Assignment(@NotNull UUID userId, @NotNull Role role, UUID departmentId, UUID supervisorMemberId) {}
    public record ProjectView(UUID id, String code, String name, LocalDate planStartDate, LocalDate planEndDate,
                              String timezone, String location, String description, Role role, UUID departmentId,
                              String departmentName, UUID memberId, boolean admin) {}
    public record Node(UUID id, UUID userId, String name, Role role, UUID departmentId, UUID supervisorMemberId,
                       boolean editable) {}
    public record Tree(List<Node> members, List<Team.Department> departments, List<Role> roles,
                       boolean manageDepartments, boolean admin, UUID memberId) {}
    public record Candidate(Person person, boolean assigned) {}
}
