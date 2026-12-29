package com.timecontour.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class Checks {
    private Checks() {
    }

    /**
     * Rejects an operation when its access condition is false.
     */
    public static void allow(boolean ok) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к действию.");
        }
    }

    /**
     * Rejects invalid input when the supplied validation condition is false.
     */
    public static void require(boolean ok, String message) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    /**
     * Rejects operations that conflict with the current resource state.
     */
    public static void conflict(boolean ok, String message) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }

    /**
     * Creates an HTTP error for a missing resource.
     */
    public static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Запись не найдена.");
    }
}
