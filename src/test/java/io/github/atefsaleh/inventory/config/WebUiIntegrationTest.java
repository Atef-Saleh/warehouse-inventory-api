package io.github.atefsaleh.inventory.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

/** The static UI must load without a token; the API behind it stays protected. */
class WebUiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void pageAndAssetsArePublic() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Warehouse Inventory")));
        mockMvc.perform(get("/js/app.js")).andExpect(status().isOk());
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
    }

    @Test
    void rootServesTheUi() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    void apiStillRequiresToken() throws Exception {
        mockMvc.perform(get("/api/warehouses")).andExpect(status().isUnauthorized());
    }
}
