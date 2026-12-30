package com.timecontour.shared;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Страница данных и общее количество записей, соответствующих фильтрам.
 */
public record PageResult<T>(List<T> items, long total) {
    /**
     * Преобразует страницу Spring Data в стабильный контракт API.
     */
    public static <T> PageResult<T> from(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getTotalElements());
    }

    /**
     * Преобразует записи страницы, сохраняя общее количество.
     */
    public <R> PageResult<R> map(Function<T, R> mapper) {
        return new PageResult<>(items.stream().map(mapper).toList(), total);
    }
}
