package io.github.atefsaleh.inventory.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

class OpenApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void apiDocsArePublicAndDescribeBearerAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Warehouse Inventory API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/warehouses']").exists())
                .andExpect(jsonPath("$.paths['/api/warehouses/{warehouseId}/products/{productId}/movements']").exists())
                // login needs no token: its security list is empty
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty());
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
