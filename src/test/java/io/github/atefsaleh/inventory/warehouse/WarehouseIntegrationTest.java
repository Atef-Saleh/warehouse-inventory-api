package io.github.atefsaleh.inventory.warehouse;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

class WarehouseIntegrationTest extends AbstractIntegrationTest {

    @Test
    void fullCrudLifecycle() throws Exception {
        String token = newUserToken();

        // create
        String location = mockMvc.perform(post("/api/warehouses")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Main", "location": "Amman"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern(".*/api/warehouses/\\d+")))
                .andExpect(jsonPath("$.name").value("Main"))
                .andExpect(jsonPath("$.location").value("Amman"))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        // read
        mockMvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Main"));

        // update
        mockMvc.perform(put(location)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Main Store", "location": "Irbid"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Main Store"))
                .andExpect(jsonPath("$.location").value("Irbid"));

        // delete, then it is gone
        mockMvc.perform(delete(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/warehouses")
                        .header(HttpHeaders.AUTHORIZATION, newUserToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void listReturnsOnlyMyWarehousesPaged() throws Exception {
        String alice = newUserToken();
        String bob = newUserToken();
        createWarehouse(alice, "A1");
        createWarehouse(alice, "A2");
        createWarehouse(alice, "A3");
        createWarehouse(bob, "B1");

        mockMvc.perform(get("/api/warehouses?page=0&size=2&sort=name,desc")
                        .header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("A3"))
                .andExpect(jsonPath("$.content[1].name").value("A2"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2));
    }

    @Test
    void sortingByUnknownFieldReturns400() throws Exception {
        mockMvc.perform(get("/api/warehouses?sort=owner.passwordHash")
                        .header(HttpHeaders.AUTHORIZATION, newUserToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/warehouses/abc").header(HttpHeaders.AUTHORIZATION, newUserToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userCannotAccessAnotherUsersWarehouse() throws Exception {
        String alice = newUserToken();
        String bob = newUserToken();
        long aliceWarehouse = createWarehouse(alice, "Alice Only");
        String url = "/api/warehouses/" + aliceWarehouse;

        // Bob gets 404, not 403: he must not even learn that this ID exists.
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(put(url)
                        .header(HttpHeaders.AUTHORIZATION, bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Hacked"}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(url).header(HttpHeaders.AUTHORIZATION, bob))
                .andExpect(status().isNotFound());

        // Alice's warehouse is untouched.
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Only"));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/warehouses")).andExpect(status().isUnauthorized());
    }
}
