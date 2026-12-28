package com.teckzun.ebusiness;

import com.teckzun.ebusiness.config.AppConfig;
import com.teckzun.ebusiness.config.GlobalExceptionHandler;
import com.teckzun.ebusiness.config.JwtAuthenticationFilter;
import com.teckzun.ebusiness.config.JwtUtils;
import com.teckzun.ebusiness.config.SecurityConfig;
import com.teckzun.ebusiness.controller.AdminOrderController;
import com.teckzun.ebusiness.controller.AdminReportController;
import com.teckzun.ebusiness.controller.OrderController;
import com.teckzun.ebusiness.controller.ProductController;
import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.OrderItem;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.CustomUserDetailsService;
import com.teckzun.ebusiness.service.OrderService;
import com.teckzun.ebusiness.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        OrderController.class,
        AdminOrderController.class,
        AdminReportController.class,
        ProductController.class
})
@Import({
        SecurityConfig.class,
        AppConfig.class,
        JwtAuthenticationFilter.class,
        JwtUtils.class,
        OrderService.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.jwtSecret=TE9DQUxfREVWX0pXVF9TRUNSRVRfS0VZX0NIQU5HRV9JTl9QUk9EVUNUSU9OXzEyMzQ1Njc4OTA=",
        "app.jwtExpirationMs=60000"
})
class Phase2CommerceIntegrityTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private ProductRepository productRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JdbcTemplate jdbcTemplate;

    @Test
    @WithMockUser(username = "buyer@example.com", roles = {"USER"})
    void multiItemOrderCalculatesExactTotalAndDeductsStockForAllItems() throws Exception {
        User buyer = new User();
        buyer.setId(7L);
        buyer.setEmail("buyer@example.com");
        buyer.setFullName("Buyer One");

        Product laptop = new Product();
        laptop.setId(1L);
        laptop.setName("Laptop");
        laptop.setPrice(new BigDecimal("1000.50"));
        laptop.setStockQuantity(5);
        laptop.setSoldQuantity(1);

        Product mouse = new Product();
        mouse.setId(2L);
        mouse.setName("Mouse");
        mouse.setPrice(new BigDecimal("25.25"));
        mouse.setStockQuantity(10);
        mouse.setSoldQuantity(0);

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(buyer));
        when(productRepository.findById(1L)).thenReturn(Optional.of(laptop));
        when(productRepository.findById(2L)).thenReturn(Optional.of(mouse));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(200L);
            return o;
        });

        String payload = """
                {
                  "items": [
                    {"productId": 1, "quantity": 1},
                    {"productId": 2, "quantity": 2}
                  ],
                  "shippingAddress": "123 Main St, Colombo",
                  "shippingPhone": "+94771234567",
                  "paymentMethod": "COD"
                }
                """;

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(1051.00))
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.shippingAddress").value("123 Main St, Colombo"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"));

        assertEquals(4, laptop.getStockQuantity());
        assertEquals(8, mouse.getStockQuantity());
    }

    @Test
    @WithMockUser(username = "buyer@example.com", roles = {"USER"})
    void idempotencyKeyPreventsDuplicateOrdersAndDoubleStockDeduction() throws Exception {
        User buyer = new User();
        buyer.setId(7L);
        buyer.setEmail("buyer@example.com");

        Order existing = new Order();
        existing.setId(501L);
        existing.setUserId(7L);
        existing.setIdempotencyKey("idem-key-123");
        existing.setTotalAmount(new BigDecimal("250.00"));
        existing.setStatus("Processing");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(buyer));
        when(orderRepository.findByIdempotencyKeyAndUserId("idem-key-123", 7L)).thenReturn(Optional.of(existing));

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "idem-key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(501));

        verify(productRepository, never()).save(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void adminCannotReopenCancelledOrderOrInflateStock() throws Exception {
        Order cancelled = new Order();
        cancelled.setId(88L);
        cancelled.setProductId(10L);
        cancelled.setQuantity(3);
        cancelled.setStatus("Cancelled");

        when(orderRepository.findById(88L)).thenReturn(Optional.of(cancelled));

        mockMvc.perform(patch("/api/admin/orders/88/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Processing\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        verify(orderRepository, never()).save(any());
    }

    @Test
    @WithMockUser(username = "buyer@example.com", roles = {"USER"})
    void customerCanCancelProcessingOrderButCannotCancelShippedOrder() throws Exception {
        User buyer = new User();
        buyer.setId(7L);
        buyer.setEmail("buyer@example.com");

        Product prod = new Product();
        prod.setId(10L);
        prod.setStockQuantity(2);
        prod.setSoldQuantity(5);

        Order processingOrder = new Order();
        processingOrder.setId(301L);
        processingOrder.setUserId(7L);
        processingOrder.setStatus("Processing");
        OrderItem item = new OrderItem();
        item.setProductId(10L);
        item.setQuantity(2);
        processingOrder.addItem(item);

        Order shippedOrder = new Order();
        shippedOrder.setId(302L);
        shippedOrder.setUserId(7L);
        shippedOrder.setStatus("Shipped");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(buyer));
        when(orderRepository.findById(301L)).thenReturn(Optional.of(processingOrder));
        when(orderRepository.findById(302L)).thenReturn(Optional.of(shippedOrder));
        when(productRepository.findById(10L)).thenReturn(Optional.of(prod));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/orders/301/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Cancelled"));

        assertEquals(4, prod.getStockQuantity());
        assertEquals(3, prod.getSoldQuantity());

        mockMvc.perform(put("/api/orders/302/cancel"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "buyer@example.com", roles = {"USER"})
    void customerCannotCompleteProcessingOrderButCanCompleteDeliveredOrder() throws Exception {
        User buyer = new User();
        buyer.setId(7L);
        buyer.setEmail("buyer@example.com");

        Order processing = new Order();
        processing.setId(401L);
        processing.setUserId(7L);
        processing.setStatus("Processing");

        Order delivered = new Order();
        delivered.setId(402L);
        delivered.setUserId(7L);
        delivered.setStatus("Delivered");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(buyer));
        when(orderRepository.findById(401L)).thenReturn(Optional.of(processing));
        when(orderRepository.findById(402L)).thenReturn(Optional.of(delivered));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/orders/401/complete"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/orders/402/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Completed"));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void monthlyReportExcludesCancelledOrdersFromRevenue() throws Exception {
        LocalDateTime date = LocalDateTime.of(2026, 12, 10, 10, 0);

        Order completed = new Order();
        completed.setId(1L);
        completed.setOrderDate(date);
        completed.setTotalAmount(new BigDecimal("100.10"));
        completed.setStatus("Completed");

        Order processing = new Order();
        processing.setId(2L);
        processing.setOrderDate(date);
        processing.setTotalAmount(new BigDecimal("200.20"));
        processing.setStatus("Processing");

        Order cancelled = new Order();
        cancelled.setId(3L);
        cancelled.setOrderDate(date);
        cancelled.setTotalAmount(new BigDecimal("999.99"));
        cancelled.setStatus("Cancelled");

        when(orderRepository.findAll()).thenReturn(List.of(completed, processing, cancelled));
        when(userRepository.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/reports/monthly-data").param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(300.30))
                .andExpect(jsonPath("$.totalOrders").value(3))
                .andExpect(jsonPath("$.cancelledOrders").value(1));
    }

    @Test
    void pagedProductsEndpointReturnsPagePayload() throws Exception {
        Product p = new Product();
        p.setId(1L);
        p.setName("Gaming Headset");
        p.setPrice(new BigDecimal("99.99"));

        when(productService.searchProducts(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p)));

        mockMvc.perform(get("/api/products/paged")
                        .param("page", "0")
                        .param("size", "10")
                        .param("search", "headset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Gaming Headset"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
