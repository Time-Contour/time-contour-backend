package com.timecontour.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class Checks {
    /**
     * Запрещает создание экземпляра класса общих проверок.
     */
    private Checks() {
    }

    /**
     * Отклоняет операцию, если условие доступа не выполнено.
     */
    public static void allow(boolean ok) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к действию.");
        }
    }

    /**
     * Отклоняет входные данные, не удовлетворяющие условию проверки.
     */
    public static void require(boolean ok, String message) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    /**
     * Отклоняет операцию, несовместимую с текущим состоянием ресурса.
     */
    public static void conflict(boolean ok, String message) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }

    /**
     * Формирует исключение HTTP 404 для отсутствующего ресурса.
     */
    public static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Запись не найдена.");
    }
}
