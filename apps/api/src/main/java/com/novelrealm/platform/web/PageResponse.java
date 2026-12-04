package com.novelrealm.platform.web;

import java.util.List;

import org.springframework.data.domain.Page;

/** A page of a paginated list: its content, its position and the size of the whole list. */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    /** The response of a Spring Data page whose content is already mapped to response records. */
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
