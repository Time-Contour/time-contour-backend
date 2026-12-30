package com.timecontour.shared;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * Единые настройки постраничной выдачи пользовательских списков.
 */
@Component
public class Pagination {
    private static final int MAX_ALLOWED_PAGE_SIZE = 100;

    private static final int MAX_ALLOWED_PAGE_NUMBER = 100_000;

    private final int pageSize;

    private final int maxPage;

    /**
     * Проверяет допустимые пределы размера страницы и её номера при создании общей конфигурации пагинации.
     */
    public Pagination(@Value("${app.pagination.page-size}") int pageSize,
                      @Value("${app.pagination.max-page}") int maxPage) {
        if (pageSize < 1 || pageSize > MAX_ALLOWED_PAGE_SIZE || maxPage < 0 || maxPage > MAX_ALLOWED_PAGE_NUMBER) {
            throw new IllegalArgumentException("Invalid pagination configuration");
        }
        this.pageSize = pageSize;
        this.maxPage = maxPage;
    }

    /**
     * Проверяет номер страницы и задаёт единый размер выборки.
     */
    public Pageable request(Integer page, Sort sort) {
        Checks.require(page == null || page >= 0 && page <= maxPage, "Проверьте номер страницы.");
        return PageRequest.of(page == null ? 0 : page, pageSize, sort);
    }

    /**
     * Возвращает запрос страницы с сортировкой, заданной в репозитории.
     */
    public Pageable request(Integer page) {
        return request(page, Sort.unsorted());
    }

    /**
     * Возвращает настроенный единый размер страницы пользовательских списков.
     */
    public int pageSize() {
        return pageSize;
    }
}
