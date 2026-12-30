package com.timecontour;

import com.timecontour.shared.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class PaginationTest {
    /**
     * Проверяет единый размер страницы, предельный номер и выбранную сортировку.
     */
    @Test
    void configuredSizeAndMaximumApplyToEveryPage() {
        Pagination pagination = new Pagination(7, 3);
        assertEquals(7, pagination.request(null).getPageSize());
        assertEquals(21, pagination.request(3, Sort.by("id")).getOffset());
        assertEquals(Sort.by("id"), pagination.request(3, Sort.by("id")).getSort());
        assertThrows(ResponseStatusException.class, () -> pagination.request(-1));
        assertThrows(ResponseStatusException.class, () -> pagination.request(4));
        assertThrows(IllegalArgumentException.class, () -> new Pagination(0, 3));
        assertThrows(IllegalArgumentException.class, () -> new Pagination(101, 3));
    }
}
