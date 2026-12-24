package io.github.atefsaleh.inventory.common.exception;

/** A request that is well-formed JSON but asks for something invalid, e.g. an unknown sort field. Maps to 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
