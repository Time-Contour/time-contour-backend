package com.timecontour.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class Checks {
    private Checks() {}
    public static void allow(boolean ok) {
        if (!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к действию.");
    }
    public static void require(boolean ok, String message) {
        if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    public static void conflict(boolean ok, String message) {
        if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
    public static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Запись не найдена.");
    }
}
