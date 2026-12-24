package io.github.atefsaleh.inventory.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

class StockMovementIntegrationTest extends AbstractIntegrationTest {

    private ResultActions move(String token, long warehouseId, long productId, String type, int quantity)
            throws Exception {
        return mockMvc.perform(post("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"type": "%s", "quantity": %d, "note": "test"}
                        """.formatted(type, quantity)));
    }

    private int currentQuantity(String token, long warehouseId, long productId) throws Exception {
        String body = mockMvc.perform(get("/api/warehouses/{w}/products/{p}", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.quantity");
    }

    @Test
    void inAndOutUpdateStockAndAreRecorded() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        long productId = createProduct(token, warehouseId, "BOLT-1"); // minQuantity 5

        move(token, warehouseId, productId, "IN", 20)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("IN"))
                .andExpect(jsonPath("$.quantity").value(20))
                .andExpect(jsonPath("$.balanceAfter").value(20))
                .andExpect(jsonPath("$.productId").value(productId));
        move(token, warehouseId, productId, "OUT", 16)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balanceAfter").value(4));

        mockMvc.perform(get("/api/warehouses/{w}/products/{p}", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.quantity").value(4))
                .andExpect(jsonPath("$.lowStock").value(true));

        // History: newest first
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].type").value("OUT"))
                .andExpect(jsonPath("$.content[1].type").value("IN"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void outOfMoreThanInStockReturns409AndChangesNothing() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        long productId = createProduct(token, warehouseId, "NUT-1");
        move(token, warehouseId, productId, "IN", 3).andExpect(status().isCreated());

        move(token, warehouseId, productId, "OUT", 4)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Insufficient stock for SKU NUT-1: requested 4, available 3"));

        assertThat(currentQuantity(token, warehouseId, productId)).isEqualTo(3);
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.totalElements").value(1)); // the failed OUT was not recorded
    }

    @Test
    void invalidMovementReturns400() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        long productId = createProduct(token, warehouseId, "P-1");

        mockMvc.perform(post("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type").exists())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    @Test
    void userCannotMoveOrSeeStockOfAnotherUsersProduct() throws Exception {
        String alice = newUserToken();
        String bob = newUserToken();
        long warehouseId = createWarehouse(alice, "Alice WH");
        long productId = createProduct(alice, warehouseId, "A-1");
        move(alice, warehouseId, productId, "IN", 10).andExpect(status().isCreated());

        move(bob, warehouseId, productId, "OUT", 10).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());

        assertThat(currentQuantity(alice, warehouseId, productId)).isEqualTo(10);
    }

    /**
     * 10 parallel OUT requests of 1 unit against 5 in stock. Whatever the timing, each request either
     * succeeds or gets 409 (not enough stock, or a concurrent update). Stock must never go negative and
     * must equal 5 minus the number of successes: no lost updates.
     */
    @Test
    void concurrentOutMovementsNeverOversellOrLoseUpdates() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        long productId = createProduct(token, warehouseId, "HOT-1");
        move(token, warehouseId, productId, "IN", 5).andExpect(status().isCreated());

        int requests = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                Callable<Integer> task = () -> {
                    start.await();
                    return move(token, warehouseId, productId, "OUT", 1)
                            .andReturn().getResponse().getStatus();
                };
                results.add(pool.submit(task));
            }
            start.countDown(); // release all threads at once
        }

        int created = 0;
        for (Future<Integer> result : results) {
            int status = result.get();
            assertThat(status).isIn(201, 409);
            if (status == 201) {
                created++;
            }
        }

        int finalQuantity = currentQuantity(token, warehouseId, productId);
        assertThat(created).isBetween(1, 5);
        assertThat(finalQuantity).isEqualTo(5 - created).isNotNegative();

        // One IN plus exactly one history row per successful OUT.
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}/movements", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.totalElements").value(1 + created));
    }
}
