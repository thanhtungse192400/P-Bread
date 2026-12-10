package com.pbread.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PageableUtils {

    public static final int MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_PAGE_SIZE = 20;

    private PageableUtils() {
    }

    public static Pageable of(int page, int size, Sort sort) {
        int safePage = Math.max(page, 0);
        int requestedSize = size <= 0 ? DEFAULT_PAGE_SIZE : size;
        int safeSize = Math.min(requestedSize, MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }
}
