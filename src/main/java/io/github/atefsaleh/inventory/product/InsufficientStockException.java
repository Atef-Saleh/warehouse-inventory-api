package io.github.atefsaleh.inventory.product;

import io.github.atefsaleh.inventory.common.exception.ConflictException;

/** An OUT movement asked for more than is in stock. A 409: the request conflicts with the current stock level. */
public class InsufficientStockException extends ConflictException {

    public InsufficientStockException(String sku, int requested, int available) {
        super("Insufficient stock for SKU " + sku + ": requested " + requested + ", available " + available);
    }
}
