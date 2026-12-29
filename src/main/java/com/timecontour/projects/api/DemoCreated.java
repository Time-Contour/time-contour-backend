package com.timecontour.projects.api;

import java.util.UUID;
import java.time.LocalDate;

public record DemoCreated(UUID project,UUID user,UUID site,UUID supply,UUID lead,UUID worker,UUID head,LocalDate today) {}
