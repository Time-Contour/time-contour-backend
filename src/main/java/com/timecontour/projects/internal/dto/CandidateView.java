package com.timecontour.projects.internal.dto;

import com.timecontour.identity.api.Person;
import jakarta.validation.constraints.*;

import java.util.*;

public record CandidateView(Person person, boolean assigned) {
}
