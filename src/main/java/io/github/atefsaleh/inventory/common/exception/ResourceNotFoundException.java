package io.github.atefsaleh.inventory.common.exception;

/**
 * Thrown when a resource does not exist OR belongs to another user.
 * Both cases map to 404 so callers cannot probe which IDs exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " " + id + " not found");
    }
}
