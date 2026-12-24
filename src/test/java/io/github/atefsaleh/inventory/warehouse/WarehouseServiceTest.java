package io.github.atefsaleh.inventory.warehouse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import io.github.atefsaleh.inventory.common.exception.BadRequestException;
import io.github.atefsaleh.inventory.common.exception.ResourceNotFoundException;
import io.github.atefsaleh.inventory.user.User;
import io.github.atefsaleh.inventory.user.UserRepository;
import io.github.atefsaleh.inventory.warehouse.dto.WarehouseRequest;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

    private static final long USER_ID = 1L;

    @Mock
    WarehouseRepository warehouses;
    @Mock
    UserRepository users;
    @InjectMocks
    WarehouseService service;

    @Test
    void updateChangesNameAndLocationOfOwnedWarehouse() {
        Warehouse warehouse = new Warehouse(new User("a@example.com", "hash"), "Old", "Amman");
        when(warehouses.findByIdAndOwnerId(10L, USER_ID)).thenReturn(Optional.of(warehouse));

        var response = service.update(USER_ID, 10L, new WarehouseRequest("New", "Irbid"));

        assertThat(response.name()).isEqualTo("New");
        assertThat(response.location()).isEqualTo("Irbid");
    }

    @Test
    void warehouseOfAnotherUserIsReportedAsNotFound() {
        when(warehouses.findByIdAndOwnerId(10L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(USER_ID, 10L, new WarehouseRequest("X", null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Warehouse 10 not found");
        assertThatThrownBy(() -> service.delete(USER_ID, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(warehouses, never()).delete(any());
    }

    @Test
    void listRejectsSortFieldsOutsideTheAllowList() {
        var pageable = PageRequest.of(0, 20, Sort.by("owner"));

        assertThatThrownBy(() -> service.list(USER_ID, pageable))
                .isInstanceOf(BadRequestException.class)
                .hasMessageStartingWith("Cannot sort by 'owner'");
    }
}
