package io.github.atefsaleh.inventory.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;
import io.github.atefsaleh.inventory.user.User;
import io.github.atefsaleh.inventory.user.UserRepository;

/** Proves against real PostgreSQL that Hibernate reports the constraint name our 409 mapping relies on. */
class ConstraintViolationsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    UserRepository users;

    @Test
    void recognisesTheUniqueEmailConstraintByName() {
        String email = uniqueEmail();
        users.saveAndFlush(new User(email, "hash"));

        DataIntegrityViolationException e = catchThrowableOfType(DataIntegrityViolationException.class,
                () -> users.saveAndFlush(new User(email, "hash")));

        assertThat(ConstraintViolations.isViolationOf(e, "uk_users_email")).isTrue();
        assertThat(ConstraintViolations.isViolationOf(e, "uk_products_warehouse_sku")).isFalse();
    }
}
