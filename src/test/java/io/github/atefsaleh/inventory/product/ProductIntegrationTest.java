package io.github.atefsaleh.inventory.product;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

class ProductIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCrudLifecycle() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        String base = "/api/warehouses/" + warehouseId + "/products";

        String location = mockMvc.perform(post(base)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("drill-01", "Cordless Drill", "TOOLS", 3, "149.99")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("DRILL-01"))       // normalized to upper case
                .andExpect(jsonPath("$.warehouseId").value(warehouseId))
                .andExpect(jsonPath("$.quantity").value(0))            // stock starts empty
                .andExpect(jsonPath("$.lowStock").value(true))         // 0 <= minQuantity 3
                .andExpect(jsonPath("$.unitPrice").value(149.99))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        mockMvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cordless Drill"));

        mockMvc.perform(put(location)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("DRILL-01", "Cordless Drill Pro", "ELECTRONICS", 0, "199.50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cordless Drill Pro"))
                .andExpect(jsonPath("$.category").value("ELECTRONICS"))
                .andExpect(jsonPath("$.unitPrice").value(199.5));

        mockMvc.perform(get(base).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(delete(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    @Test
    void quantityCannotBeSetThroughUpdate() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        long productId = createProduct(token, warehouseId, "BOX-1");

        mockMvc.perform(put("/api/warehouses/{w}/products/{p}", warehouseId, productId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku": "BOX-1", "name": "Box", "category": "OTHER",
                                 "minQuantity": 1, "unitPrice": 2.00, "quantity": 9999}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0));
    }

    @Test
    void duplicateSkuInSameWarehouseReturns409() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        createProduct(token, warehouseId, "SKU-1");

        mockMvc.perform(post("/api/warehouses/{w}/products", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("sku-1", "Other", "FOOD", 0, "1.00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("SKU SKU-1 already exists in this warehouse"));
    }

    @Test
    void updatingToAnotherProductsSkuReturns409() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");
        createProduct(token, warehouseId, "SKU-1");
        long second = createProduct(token, warehouseId, "SKU-2");

        mockMvc.perform(put("/api/warehouses/{w}/products/{p}", warehouseId, second)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("SKU-1", "Second", "FOOD", 0, "1.00")))
                .andExpect(status().isConflict());
    }

    @Test
    void sameSkuInDifferentWarehousesIsAllowed() throws Exception {
        String token = newUserToken();
        createProduct(token, createWarehouse(token, "A"), "SHARED");
        createProduct(token, createWarehouse(token, "B"), "SHARED");
    }

    @Test
    void invalidBodyReturns400WithFieldErrors() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");

        mockMvc.perform(post("/api/warehouses/{w}/products", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku": "bad sku!", "name": "", "minQuantity": -1, "unitPrice": 1.999}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sku").exists())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.category").exists())
                .andExpect(jsonPath("$.errors.minQuantity").exists())
                .andExpect(jsonPath("$.errors.unitPrice").exists());
    }

    @Test
    void unknownCategoryReturns400() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Main");

        mockMvc.perform(post("/api/warehouses/{w}/products", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("X1", "X", "WEAPONS", 0, "1.00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void productIsOnlyReachableThroughItsOwnWarehouse() throws Exception {
        String token = newUserToken();
        long warehouseA = createWarehouse(token, "A");
        long warehouseB = createWarehouse(token, "B");
        long productInA = createProduct(token, warehouseA, "P1");

        mockMvc.perform(get("/api/warehouses/{w}/products/{p}", warehouseB, productInA)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotAccessAnotherUsersProducts() throws Exception {
        String alice = newUserToken();
        String bob = newUserToken();
        long aliceWarehouse = createWarehouse(alice, "Alice WH");
        long aliceProduct = createProduct(alice, aliceWarehouse, "SECRET-1");
        long bobWarehouse = createWarehouse(bob, "Bob WH");

        // Through Alice's warehouse URL
        mockMvc.perform(get("/api/warehouses/{w}/products", aliceWarehouse)
                        .header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}", aliceWarehouse, aliceProduct)
                        .header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/warehouses/{w}/products/{p}", aliceWarehouse, aliceProduct)
                        .header(HttpHeaders.AUTHORIZATION, bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("HACKED", "Hacked", "OTHER", 0, "0.00")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/warehouses/{w}/products/{p}", aliceWarehouse, aliceProduct)
                        .header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/warehouses/{w}/products", aliceWarehouse)
                        .header(HttpHeaders.AUTHORIZATION, bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("INJECT", "Injected", "OTHER", 0, "0.00")))
                .andExpect(status().isNotFound());

        // Through Bob's own warehouse URL with Alice's product ID
        mockMvc.perform(get("/api/warehouses/{w}/products/{p}", bobWarehouse, aliceProduct)
                        .header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());

        // Alice's data is unchanged and nothing was injected
        mockMvc.perform(get("/api/warehouses/{w}/products", aliceWarehouse)
                        .header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].sku").value("SECRET-1"));
    }

    @Test
    void deletingWarehouseDeletesItsProducts() throws Exception {
        String token = newUserToken();
        long warehouseId = createWarehouse(token, "Temp");
        createProduct(token, warehouseId, "GONE-1");

        mockMvc.perform(delete("/api/warehouses/{w}", warehouseId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/warehouses/{w}/products", warehouseId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }
}
