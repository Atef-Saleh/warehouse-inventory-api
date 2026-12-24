package io.github.atefsaleh.inventory.product;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

/**
 * Fixture (one warehouse, fresh for each test):
 *   DRILL-1  "Cordless Drill"   TOOLS        149.99  qty 10  min 2  -> not low
 *   SAW-1    "Hand Saw"         TOOLS         25.00  qty  1  min 3  -> low
 *   APPLE-1  "Green Apple"      FOOD           0.50  qty  0  min 0  -> low (0 <= 0)
 *   TV-1     "TV 50% Off Promo" ELECTRONICS  499.00  qty  5  min 1  -> not low
 */
class ProductFilterIntegrationTest extends AbstractIntegrationTest {

    private String token;
    private long warehouseId;

    @BeforeEach
    void createFixture() throws Exception {
        token = newUserToken();
        warehouseId = createWarehouse(token, "Filter WH");
        product("DRILL-1", "Cordless Drill", "TOOLS", 2, "149.99", 10);
        product("SAW-1", "Hand Saw", "TOOLS", 3, "25.00", 1);
        product("APPLE-1", "Green Apple", "FOOD", 0, "0.50", 0);
        product("TV-1", "TV 50% Off Promo", "ELECTRONICS", 1, "499.00", 5);
        // Another user's matching product must never show up.
        String other = newUserToken();
        long otherWarehouse = createWarehouse(other, "Other");
        createProduct(other, otherWarehouse, "DRILL-1");
    }

    private void product(String sku, String name, String category, int min, String price, int stock)
            throws Exception {
        String body = mockMvc.perform(post("/api/warehouses/{w}/products", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(sku, name, category, min, price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        if (stock > 0) {
            mockMvc.perform(post("/api/warehouses/{w}/products/{p}/movements", warehouseId, id)
                            .header(HttpHeaders.AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"type": "IN", "quantity": %d}
                                    """.formatted(stock)))
                    .andExpect(status().isCreated());
        }
    }

    private ResultActions search(String query) throws Exception {
        return mockMvc.perform(get("/api/warehouses/" + warehouseId + "/products?" + query)
                .header(HttpHeaders.AUTHORIZATION, token));
    }

    @Test
    void noFiltersReturnsAllOfMyProducts() throws Exception {
        search("").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void filtersByCategory() throws Exception {
        search("category=TOOLS")
                .andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("DRILL-1", "SAW-1")));
    }

    @Test
    void filtersByLowStock() throws Exception {
        search("lowStock=true")
                .andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("SAW-1", "APPLE-1")));
        search("lowStock=false")
                .andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("DRILL-1", "TV-1")));
    }

    @Test
    void filtersByPriceRangeInclusive() throws Exception {
        search("minPrice=25&maxPrice=149.99")
                .andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("DRILL-1", "SAW-1")));
    }

    @Test
    void searchesNameAndSkuCaseInsensitively() throws Exception {
        search("q=DRILL").andExpect(jsonPath("$.content[*].sku", contains("DRILL-1")));
        search("q=apple").andExpect(jsonPath("$.content[*].sku", contains("APPLE-1")));
    }

    @Test
    void likeWildcardsAreTreatedAsLiteralText() throws Exception {
        // "%" must match a literal percent sign, not "anything"; "_" must not match "any one character".
        searchText("50%").andExpect(jsonPath("$.content[*].sku", contains("TV-1")));
        searchText("%").andExpect(jsonPath("$.content[*].sku", contains("TV-1")));
        searchText("_").andExpect(jsonPath("$.totalElements").value(0));
    }

    /** Passes q via param() so MockMvc does not URL-encode "%" a second time. */
    private ResultActions searchText(String q) throws Exception {
        return mockMvc.perform(get("/api/warehouses/{w}/products", warehouseId)
                .param("q", q)
                .header(HttpHeaders.AUTHORIZATION, token));
    }

    @Test
    void combinesFiltersWithSortingAndPaging() throws Exception {
        search("category=TOOLS&sort=unitPrice,desc&size=1&page=0")
                .andExpect(jsonPath("$.content[*].sku", contains("DRILL-1")))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        search("category=TOOLS&sort=unitPrice,desc&size=1&page=1")
                .andExpect(jsonPath("$.content[*].sku", contains("SAW-1")));
    }

    @Test
    void sortsByQuantity() throws Exception {
        search("sort=quantity,asc")
                .andExpect(jsonPath("$.content[*].sku", contains("APPLE-1", "SAW-1", "TV-1", "DRILL-1")));
    }

    @Test
    void minPriceGreaterThanMaxPriceReturns400() throws Exception {
        search("minPrice=100&maxPrice=10")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.priceRangeValid").value("minPrice must not be greater than maxPrice"));
    }

    @Test
    void unconvertibleFilterValuesReturn400WithoutLeakingJavaTypes() throws Exception {
        search("category=WEAPONS&lowStock=maybe")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.category").value("Invalid value"))
                .andExpect(jsonPath("$.errors.lowStock").value("Invalid value"))
                .andExpect(content().string(not(containsString("java."))));
    }

    @Test
    void negativePriceReturns400() throws Exception {
        search("minPrice=-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.minPrice").exists());
    }

    @Test
    void pageSizeIsCappedAt100() throws Exception {
        search("size=5000").andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100));
    }
}
