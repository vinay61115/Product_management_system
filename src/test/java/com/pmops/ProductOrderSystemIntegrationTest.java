package com.pmops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductOrderSystemIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String username, String password) throws Exception {
        String payload = String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    void roleBasedAccessAndFullOrderLifecycleWithInventoryRules() throws Exception {
        String superAdminToken = loginAndGetToken("superadmin", "SuperAdmin@123");
        String adminToken = loginAndGetToken("admin", "Admin@123");

        // Register a fresh customer user
        String registerPayload = """
                {
                  "username": "alice",
                  "email": "alice@example.com",
                  "password": "Password@123",
                  "fullName": "Alice Buyer"
                }
                """;
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn();
        String userToken = objectMapper.readTree(registerResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        // 0. Static Web UI assets are publicly accessible
        mockMvc.perform(get("/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/styles.css")).andExpect(status().isOk());
        mockMvc.perform(get("/app.js")).andExpect(status().isOk());

        // 1. Unauthenticated access -> 401
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());

        // 2. USER cannot access admin or super-admin endpoints -> 403
        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"sku\":\"X1\",\"price\":10,\"quantity\":5}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/super-admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 3. ADMIN cannot access super-admin endpoints -> 403
        mockMvc.perform(post("/api/super-admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Electronics\",\"description\":\"Gadgets\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/super-admin/orders")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // 4. SUPER_ADMIN creates category
        MvcResult catResult = mockMvc.perform(post("/api/super-admin/categories")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Electronics\",\"description\":\"Computers & Accessories\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Electronics"))
                .andReturn();
        Long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        // 5. Validation check: negative price & blank name -> 400 with validationErrors
        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"sku\":\"BAD\",\"price\":-5,\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.price").exists())
                .andExpect(jsonPath("$.validationErrors.quantity").exists());

        // 6. ADMIN creates product, updates price/inventory, assigns category
        String createProdPayload = """
                {
                  "name": "Mechanical Keyboard",
                  "sku": "KB-100",
                  "description": "RGB Mechanical Keyboard",
                  "price": 120.00,
                  "quantity": 5,
                  "enabled": true
                }
                """;
        MvcResult prodResult = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProdPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableQuantity").value(5))
                .andReturn();
        Long productId = objectMapper.readTree(prodResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/admin/products/" + productId + "/category")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + categoryId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Electronics"));

        mockMvc.perform(patch("/api/admin/products/" + productId + "/price")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":99.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(99.50));

        // 7. SUPER_ADMIN also has ADMIN permissions (can update inventory)
        mockMvc.perform(put("/api/admin/products/" + productId + "/inventory")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(10));

        // 8. USER views products by category
        mockMvc.perform(get("/api/products/category/" + categoryId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("KB-100"));

        // 9. USER adds address
        String addressPayload = """
                {
                  "recipientName": "Alice Buyer",
                  "phone": "+1-555-0100",
                  "street": "123 Market St",
                  "city": "Austin",
                  "state": "TX",
                  "postalCode": "78701",
                  "country": "USA",
                  "isDefault": true
                }
                """;
        MvcResult addrResult = mockMvc.perform(post("/api/addresses")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressPayload))
                .andExpect(status().isCreated())
                .andReturn();
        Long addressId = objectMapper.readTree(addrResult.getResponse().getContentAsString()).get("id").asLong();

        // 10. USER cannot add more than available inventory -> 409 Conflict
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"quantity\":15}"))
                .andExpect(status().isConflict());

        // 11. USER adds 3 units and updates to 4 units
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"quantity\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validated").value(false));

        mockMvc.perform(put("/api/cart/items/" + productId)
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(398.00));

        // 12. Mandatory Cart Validation before payment: checkout without validating -> 400 Bad Request
        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + ",\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Cart validation before payment is mandatory")));

        // 13. Validate cart -> succeeds
        mockMvc.perform(post("/api/cart/validate")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalAmount").value(398.00));

        // 14. Simulate stock drop below cart quantity before checkout -> checkout fails (409) and stock stays intact
        mockMvc.perform(put("/api/admin/products/" + productId + "/inventory")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + ",\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Insufficient inventory")));

        // Verify inventory was NOT reduced on failed checkout
        mockMvc.perform(get("/api/products/" + productId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(2));

        // 15. Replenish inventory to 10, re-validate cart, and checkout successfully -> inventory becomes 6
        mockMvc.perform(put("/api/admin/products/" + productId + "/inventory")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":10}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cart/validate")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + ",\"paymentMethod\":\"CARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.totalAmount").value(398.00))
                .andExpect(jsonPath("$.items[0].quantity").value(4));

        // Verify inventory reduced from 10 to 6
        mockMvc.perform(get("/api/products/" + productId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(6));

        // Verify cart was cleared after order
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        // 16. SUPER_ADMIN views all orders
        mockMvc.perform(get("/api/super-admin/orders")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("alice"));

        // 17. ADMIN disables product -> USER can no longer see it in enabled catalog
        mockMvc.perform(patch("/api/admin/products/" + productId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 18. SUPER_ADMIN manages users & roles
        MvcResult usersRes = mockMvc.perform(get("/api/super-admin/users")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode usersArr = objectMapper.readTree(usersRes.getResponse().getContentAsString());
        Long aliceId = null;
        for (JsonNode u : usersArr) {
            if ("alice".equals(u.get("username").asText())) {
                aliceId = u.get("id").asLong();
            }
        }
        mockMvc.perform(patch("/api/super-admin/users/" + aliceId + "/role")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
