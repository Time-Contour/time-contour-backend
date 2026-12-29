package com.timecontour.shared;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** Единые настройки постраничной выдачи пользовательских списков. */
@Component
public class Pagination {
    private final int pageSize;
    private final int maxPage;

    public Pagination(@Value("${app.pagination.page-size}") int pageSize,
                      @Value("${app.pagination.max-page}") int maxPage) {
        if (pageSize < 1 || pageSize > 100 || maxPage < 0 || maxPage > 100000) {
            throw new IllegalArgumentException("Invalid pagination configuration");
        }
        this.pageSize = pageSize;
        this.maxPage = maxPage;
    }

    /** Проверяет номер страницы и задаёт единый размер выборки. */
    public Pageable request(Integer page, Sort sort) {
        Checks.require(page == null || page >= 0 && page <= maxPage, "Проверьте номер страницы.");
        return PageRequest.of(page == null ? 0 : page, pageSize, sort);
    }

    /** Возвращает запрос страницы с сортировкой, заданной в репозитории. */
    public Pageable request(Integer page) {
        return request(page, Sort.unsorted());
    }

    /** Возвращает размер страницы для отображения составных структур. */
    public int pageSize() {
        return pageSize;
    }
}
