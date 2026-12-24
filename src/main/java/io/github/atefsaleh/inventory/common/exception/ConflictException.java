package io.github.atefsaleh.inventory.common.exception;

/**
 * Thrown when a request clashes with the current state of the data,
 * e.g. duplicate email, duplicate SKU or not enough stock. Maps to 409.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
