package com.timecontour.identity.api;

import java.util.UUID;

public record Person(UUID id, String name, String email) {
}
