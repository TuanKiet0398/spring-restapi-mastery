package com.spring.springrestwithai.dto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import com.spring.springrestwithai.exception.InvalidRequestException;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Paginated list payload: {@code { meta: { page, pageSize, pages, total }, result: [...] }}.
 * {@code page} is 1-based, matching the {@code page} query parameter.
 */
public record PageResponse<T>(Meta meta, List<T> result) {

    public static final int MAX_PAGE_SIZE = 100;

    public record Meta(int page, int pageSize, int pages, long total) {
    }

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                new Meta(page.getNumber() + 1, page.getSize(), page.getTotalPages(), page.getTotalElements()),
                page.getContent());
    }

    /**
     * Builds a {@link Pageable} from the list query parameters.
     *
     * @param page           1-based page number, at least 1
     * @param size           page size, 1..{@value #MAX_PAGE_SIZE}
     * @param sort           {@code field} or {@code field,asc|desc}; field must be in {@code sortableFields}
     * @param sortableFields entity properties the caller allows sorting on
     * @throws InvalidRequestException when any parameter is out of range or not allowed (400)
     */
    public static Pageable toPageable(int page, int size, String sort, Set<String> sortableFields) {
        if (page < 1) {
            throw new InvalidRequestException("page phải lớn hơn hoặc bằng 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size phải từ 1 đến " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page - 1, size, parseSort(sort, sortableFields));
    }

    private static Sort parseSort(String sort, Set<String> sortableFields) {
        String[] parts = sort.split(",", -1);
        String field = parts[0].trim();
        if (parts.length > 2 || !sortableFields.contains(field)) {
            throw new InvalidRequestException("sort không hợp lệ: '" + sort + "', các trường cho phép: "
                    + sortableFields.stream().sorted().toList());
        }
        String direction = parts.length == 2 ? parts[1].trim().toLowerCase(Locale.ROOT) : "asc";
        if (!direction.equals("asc") && !direction.equals("desc")) {
            throw new InvalidRequestException("Hướng sắp xếp phải là asc hoặc desc");
        }
        Sort result = Sort.by(Sort.Direction.fromString(direction), field);
        // Tie-break on id so rows with equal sort values never shift between pages.
        return field.equals("id") ? result : result.and(Sort.by("id"));
    }
}
