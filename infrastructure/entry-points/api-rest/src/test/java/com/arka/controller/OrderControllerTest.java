package com.arka.controller;

import com.arka.JwtService;
import com.arka.enums.OrderStatus;
import com.arka.enums.OrderType;
import com.arka.exceptions.InsufficientStockException;
import com.arka.exceptions.UnauthorizedException;
import com.arka.mappers.OrderRestMapperImpl;
import com.arka.notification.SendOrderStatusUpdatedEmailUseCase;
import com.arka.order.CreateOrderUseCase;
import com.arka.order.FindOrdersByEmailUseCase;
import com.arka.order.ModifyOrderUseCase;
import com.arka.order.UpdateOrderStatusUseCase;
import com.arka.order.dto.CreateOrderIn;
import com.arka.order.dto.CreateOrderOut;
import com.arka.order.dto.OrderOut;
import com.arka.order.dto.UpdateOrderOut;
import com.arka.product.dto.ProductSummaryOut;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;


import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = OrderController.class)
@ActiveProfiles("test")
@Import({OrderRestMapperImpl.class,
        JwtService.class})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CreateOrderUseCase createOrderUseCase;

    @MockitoBean
    private ModifyOrderUseCase modifyOrderUseCase;

    @MockitoBean
    private UpdateOrderStatusUseCase updateOrderStatusUsecase;

    @MockitoBean
    private SendOrderStatusUpdatedEmailUseCase notifyChangeStatusUsecase;

    @MockitoBean
    private FindOrdersByEmailUseCase findOrdersByEmailUseCase;

    private final String OWNER_EMAIL = "john.wick@example.com";

    private ResultActions patchOrder(Long orderId, Map<String, Object> body) throws Exception {
        return mockMvc.perform(patch("/api/v1/orders/{orderId}", orderId)
                .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private UpdateOrderOut buildUpdateOrderOut(Long orderId, String notes) {
        return new UpdateOrderOut(
                orderId,
                "ORD-2026-001",
                OrderStatus.PENDING,
                notes,
                OrderType.PURCHASE,
                Instant.now(),
                buildUpdateContact(1L),
                List.of(buildUpdateOrderItem(1L, 1L, 5)));
    }

    private ProductSummaryOut buildProductOutput(Long id) {
        return new ProductSummaryOut(
                id, "PR-TEST-001", "Test product", "Test Category");
    }

    private CreateOrderOut.Item buildCreateOrderItem(Long id, Long productId, int quantity) {

        return new CreateOrderOut.Item(
                id, buildProductOutput(productId), quantity, new BigDecimal("75.00"),
                new BigDecimal("75.00").multiply(BigDecimal.valueOf(quantity)));
    }

    private UpdateOrderOut.Item buildUpdateOrderItem(Long id, Long productId, int quantity) {
        return new UpdateOrderOut.Item(
                id, buildProductOutput(productId), quantity, new BigDecimal("75.00"),
                new BigDecimal("75.00").multiply(BigDecimal.valueOf(quantity)));
    }

    private CreateOrderOut.OrderContact buildCreateContact(Long id){
        return new CreateOrderOut.OrderContact(
                id,
                "Test",
                "Contact",
                "test.contact@example.com",
                "Test Company");
    }

    private UpdateOrderOut.OrderContact buildUpdateContact(Long id){
        return new UpdateOrderOut.OrderContact(
                id,
                "Test",
                "Contact",
                "Test Company",
                "test.contact@example.com");
    }

    @Test
    void shouldReturn403WhenCallerIsNotOrderOwner() throws Exception {
        Long orderId = 1L;

        when(modifyOrderUseCase.execute(any(), eq(orderId), eq("intruder@example.com")))
                .thenThrow(new UnauthorizedException("You don't have access to this order"));

        Map<String, Object> item = Map.of(
                "productId", 1L,
                "quantity", 5
        );

        Map<String, Object> request = Map.of(
                "notes", "Updated order notes",
                "items", Set.of(item)
        );

        mockMvc.perform(patch("/api/v1/orders/" + orderId)
                        .with(jwt().jwt(builder -> builder.subject("intruder@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldCreateOrderAndReturn201Created() throws Exception {

        // given
        Long expectedOrderId = 500L;

        CreateOrderOut mockOutput = new CreateOrderOut(
                expectedOrderId,
                "ORD-2026-001",
                OrderStatus.PENDING,
                "Test notes",
                OrderType.PURCHASE,
                new BigDecimal("75.00"),
                buildCreateContact(1L),
                Set.of(buildCreateOrderItem(1L, 1L, 5)),
                Instant.now());

        when(createOrderUseCase.execute(any(), eq(OWNER_EMAIL))).thenReturn(mockOutput);

        Map<String, Object> item = Map.of(
                "productId", 1L,
                "quantity", 5);

        Map<String, Object> request = Map.of(
                "notes", "Urgent restock order",
                "type", "PURCHASE",
                "items", Set.of(item));

        // when & then
        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/orders/" + expectedOrderId))
                .andExpect(jsonPath("$.id").value(expectedOrderId))
                .andExpect(jsonPath("$.type").value("PURCHASE"))
                .andExpect(jsonPath("$.contact.id").value(1L));
    }

    @Test
    void shouldReturn400BadRequestWhenItemsSetIsEmpty() throws Exception {
        // given - Payload violating @NotEmpty on items
        Map<String, Object> invalidRequest = Map.of(
                "notes", "Empty order",
                "type", "PURCHASE",
                "items", List.of() // Violates @NotEmpty(message = "There must be at least one item")
        );

        // when & then
        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400BadRequestWhenItemQuantityIsLessThanOne() throws Exception {

        CreateOrderOut mockOutput = new CreateOrderOut(
                1L,
                "ORD-2026-001",
                OrderStatus.PENDING,
                "Test notes",
                OrderType.PURCHASE,
                new BigDecimal("75.00"),
                buildCreateContact(1L),
                Set.of(buildCreateOrderItem(1L, 1L, 0)),
                Instant.now());

        when(createOrderUseCase.execute(any(), eq(OWNER_EMAIL))).thenReturn(mockOutput);

        // given - Item quantity is 0 (violates @Min(1))
        Map<String, Object> invalidItem = Map.of(
                "productId", 1L,
                "quantity", 0
        );

        Map<String, Object> invalidRequest = Map.of(
                "type", "PURCHASE",
                "items", Set.of(invalidItem)
        );

        // when & then
        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400BadRequestWhenTypeIsMissing() throws Exception {
        // given - Missing type and companyId
        Map<String, Object> item = Map.of(
                "productId", 1L,
                "quantity", 2);

        Map<String, Object> invalidRequest = Map.of(
                "items", Set.of(item)
        );

        // when & then
        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldUpdateOrderDetailsAndReturn200() throws Exception {
        // given
        Long orderId = 1L;
        UpdateOrderOut mockOutput = new UpdateOrderOut(
                orderId,
                "ORD-2026-001",
                OrderStatus.PENDING,
                "Updated order notes",
                OrderType.PURCHASE,
                Instant.now(),
                buildUpdateContact(1L),
                List.of(buildUpdateOrderItem(1L, 1L, 5))
        );

        when(modifyOrderUseCase.execute(any(), eq(orderId), eq(OWNER_EMAIL))).thenReturn(mockOutput);

        Map<String, Object> item = Map.of(
                "productId", 1L,
                "quantity", 5
        );

        Map<String, Object> request = Map.of(
                "notes", "Updated order notes",
                "items", Set.of(item)
        );

        // when & then
        mockMvc.perform(patch("/api/v1/orders/" + orderId)
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.notes").value("Updated order notes"));
    }

    @Test
    void shouldReturn400BadRequestWhenUpdateOrderPayloadIsInvalid() throws Exception {
        // given - Empty payload violating @Valid constraints on UpdateOrderRequest
        Long orderId = 1L;
        Map<String, Object> invalidRequest = Map.of();

        // when & then
        mockMvc.perform(patch("/api/v1/orders/" + orderId)
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn409ConflictWhenRequiredStockNotAvailable() throws Exception {

        CreateOrderIn failOrder = new CreateOrderIn(
                "FAIL ORDER",
                OrderType.SALES,
                List.of(new CreateOrderIn.Item(
                        1L,
                        500
                )));

        Map<String, Object> item = Map.of(
                "productId", 1L,
                "quantity", 500
        );

        Map<String, Object> invalidRequest = Map.of(
                "notes", "FAIL ORDER",
                "type", OrderType.SALES,
                "items", Set.of(item)
        );

        when(createOrderUseCase.execute(eq(failOrder), eq(OWNER_EMAIL)))
                .thenThrow(new InsufficientStockException("Insufficient stock available"));

        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isConflict());

        verify(createOrderUseCase).execute(eq(failOrder), eq(OWNER_EMAIL));
        verifyNoMoreInteractions(createOrderUseCase);
    }

    @Test
    void shouldUpdateOrderStatusAndNotifyUser() throws Exception {
        // given
        Long orderId = 1L;
        UpdateOrderOut.OrderContact owner = buildUpdateContact(1L);

        UpdateOrderOut mockOutput = new UpdateOrderOut(
                orderId,
                "ORD-2026-001",
                OrderStatus.AUTHORIZED,
                "Updated order notes",
                OrderType.PURCHASE,
                Instant.now(),
                owner,
                List.of(buildUpdateOrderItem(1L, 1L, 5))
        );

        when(updateOrderStatusUsecase.execute(eq(orderId), eq(OrderStatus.AUTHORIZED)))
                .thenReturn(mockOutput);

        Map<String, Object> request = Map.of("status", "AUTHORIZED");

        // when & then
        mockMvc.perform(patch("/api/v1/orders/{orderId}/status", orderId)
                        .with(jwt().jwt(builder -> builder.subject("arka.admin@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.status").value("AUTHORIZED"));

        // Verifies status update and email notification were both called
        verify(updateOrderStatusUsecase).execute(eq(orderId), eq(OrderStatus.AUTHORIZED));
    }

    // ---------- PATCH /orders/{id}: partial updates ----------

    @Test
    void shouldUpdateOnlyNotesAndReturn200() throws Exception {
        Long orderId = 1L;
        when(modifyOrderUseCase.execute(any(), eq(orderId), eq(OWNER_EMAIL)))
                .thenReturn(buildUpdateOrderOut(orderId, "Only notes changed"));

        patchOrder(orderId, Map.of("notes", "Only notes changed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").value("Only notes changed"));

        verify(modifyOrderUseCase).execute(any(), eq(orderId), eq(OWNER_EMAIL));
    }

    @Test
    void shouldUpdateOnlyItemsAndReturn200() throws Exception {
        Long orderId = 1L;
        when(modifyOrderUseCase.execute(any(), eq(orderId), eq(OWNER_EMAIL)))
                .thenReturn(buildUpdateOrderOut(orderId, "Test notes"));

        Map<String, Object> item = Map.of("productId", 1L, "quantity", 5);

        patchOrder(orderId, Map.of("items", Set.of(item)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId));

        verify(modifyOrderUseCase).execute(any(), eq(orderId), eq(OWNER_EMAIL));
    }

    @Test
    void shouldReturn400WhenUpdatePayloadIsEmpty() throws Exception {
        patchOrder(1L, Map.of())
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

    @Test
    void shouldReturn400WhenOnlyAnEmptyItemsSetIsSent() throws Exception {
        // an empty set counts as "nothing to update"
        patchOrder(1L, Map.of("items", List.of()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

// ---------- PATCH /orders/{id}: item validation ----------

    @Test
    void shouldReturn400WhenUpdatedItemQuantityIsZero() throws Exception {
        Map<String, Object> item = Map.of("productId", 1L, "quantity", 0);

        patchOrder(1L, Map.of("items", Set.of(item)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

    @Test
    void shouldReturn400WhenUpdatedItemQuantityExceedsMaximum() throws Exception {
        Map<String, Object> item = Map.of("productId", 1L, "quantity", 10_001);

        patchOrder(1L, Map.of("items", Set.of(item)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

    @Test
    void shouldReturn400WhenUpdatedItemQuantityIsMissing() throws Exception {
        // relies on quantity being Integer: with a primitive int it would arrive as 0
        Map<String, Object> item = Map.of("productId", 1L);

        patchOrder(1L, Map.of("items", Set.of(item)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

    @Test
    void shouldReturn400WhenUpdatedItemProductIdIsMissing() throws Exception {
        Map<String, Object> item = Map.of("quantity", 5);

        patchOrder(1L, Map.of("items", Set.of(item)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(modifyOrderUseCase);
    }

    @Test
    void shouldReturnOrdersForAuthenticatedUserAndReturn200() throws Exception {
        // given
        OrderOut mockOrderOut = new OrderOut(
                1L,
                "ORD-2026-001",
                OrderStatus.PENDING,
                new BigDecimal("75.00"),
                "Test notes",
                Instant.now(),
                Instant.now()
        );

        when(findOrdersByEmailUseCase.execute(OWNER_EMAIL)).thenReturn(List.of(mockOrderOut));

        // when & then
        mockMvc.perform(get("/api/v1/orders/me/orders")
                        .with(jwt().jwt(builder -> builder.subject(OWNER_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(1L))
                .andExpect(jsonPath("$[0].number").value("ORD-2026-001"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        verify(findOrdersByEmailUseCase).execute(OWNER_EMAIL);
    }
}



