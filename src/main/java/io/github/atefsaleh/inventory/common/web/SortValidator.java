package io.github.atefsaleh.inventory.common.web;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import io.github.atefsaleh.inventory.common.exception.BadRequestException;

/**
 * Only fields in an allow-list may be used in "?sort=". Without this, an unknown field would
 * fail deep inside the query as a 500, and clients could sort by fields we never meant to expose.
 */
public final class SortValidator {

    private SortValidator() {
    }

    public static Pageable validate(Pageable pageable, Set<String> allowedFields) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedFields.contains(order.getProperty())) {
                throw new BadRequestException(
                        "Cannot sort by '" + order.getProperty() + "'. Allowed: " + String.join(", ", allowedFields));
            }
        }
        return pageable;
    }
}
