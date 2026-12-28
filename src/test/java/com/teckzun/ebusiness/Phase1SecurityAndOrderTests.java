package com.teckzun.ebusiness;

import com.teckzun.ebusiness.config.AppConfig;
import com.teckzun.ebusiness.config.GlobalExceptionHandler;
import com.teckzun.ebusiness.config.JwtAuthenticationFilter;
import com.teckzun.ebusiness.config.JwtUtils;
import com.teckzun.ebusiness.config.SecurityConfig;
import com.teckzun.ebusiness.controller.AdminOrderController;
import com.teckzun.ebusiness.controller.CategoryController;
import com.teckzun.ebusiness.controller.OrderController;
import com.teckzun.ebusiness.controller.ProductController;
import com.teckzun.ebusiness.model.Order;
import com.teckzun.ebusiness.model.Product;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.CategoryService;
import com.teckzun.ebusiness.service.CustomUserDetailsService;
import com.teckzun.ebusiness.service.OrderService;
import com.teckzun.ebusiness.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        OrderController.class,
        AdminOrderController.class,
        ProductController.class,
        CategoryController.class
})
@Import({SecurityConfig.class, AppConfig.class, JwtAuthenticationFilter.class, JwtUtils.class, OrderService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwtSecret=TE9DQUxfREVWX0pXVF9TRUNSRVRfS0VZX0NIQU5HRV9JTl9QUk9EVUNUSU9OXzEyMzQ1Njc4OTA=",
        "app.jwtExpirationMs=604800000"
})
class Phase1SecurityAndOrderTests {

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
    private CategoryService categoryService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JdbcTemplate jdbcTemplate;

    @Test
    void unauthenticatedUserCannotCreateOrder() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"quantity\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = {"USER"})
    void customerCannotCreateProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phone\",\"price\":100}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@teckzuno.com", roles = {"ADMIN"})
    void adminCanCreateProduct() throws Exception {
        Product saved = new Product();
        saved.setId(1L);
        saved.setName("Phone");
        saved.setPrice(BigDecimal.valueOf(100));
        when(productService.addProduct(any())).thenReturn(saved);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phone\",\"price\":100}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Phone"));
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = {"USER"})
    void customerCannotDeleteCategory() throws Exception {
        mockMvc.perform(delete("/api/categories/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = {"USER"})
    void createOrderCalculatesPriceServerSideAndDeductsStock() throws Exception {
        User customer = new User();
        customer.setId(42L);
        customer.setEmail("customer@example.com");
        customer.setFullName("Test Customer");

        Product product = new Product();
        product.setId(10L);
        product.setName("Smart Watch");
        product.setPrice(new BigDecimal("250.00"));
        product.setStockQuantity(5);
        product.setSoldQuantity(2);
        product.setImageUrl("data:image/png;base64,abc");

        when(userRepository.findByEmail("customer@example.com")).thenReturn(Optional.of(customer));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });

        // Client attempts to spoof userId=999, totalAmount=0.01, status=Completed
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":999,\"productId\":10,\"quantity\":3,\"totalAmount\":0.01,\"status\":\"Completed\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.totalAmount").value(750.00))
                .andExpect(jsonPath("$.status").value("Processing"))
                .andExpect(jsonPath("$.productName").value("Smart Watch"));

        assertEquals(2, product.getStockQuantity());
        assertEquals(5, product.getSoldQuantity());
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = {"USER"})
    void createOrderRejectsQuantityExceedingStock() throws Exception {
        User customer = new User();
        customer.setId(42L);
        customer.setEmail("customer@example.com");

        Product product = new Product();
        product.setId(10L);
        product.setName("Smart Watch");
        product.setPrice(new BigDecimal("250.00"));
        product.setStockQuantity(2);

        when(userRepository.findByEmail("customer@example.com")).thenReturn(Optional.of(customer));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":10,\"quantity\":5}"))
                .andExpect(status().isBadRequest());

        verify(orderRepository, never()).save(any());
        assertEquals(2, product.getStockQuantity());
    }

    @Test
    @WithMockUser(username = "customer@example.com", roles = {"USER"})
    void customerCannotViewAnotherUsersOrders() throws Exception {
        User customer = new User();
        customer.setId(42L);
        customer.setEmail("customer@example.com");

        when(userRepository.findByEmail("customer@example.com")).thenReturn(Optional.of(customer));

        mockMvc.perform(get("/api/orders/user/999"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@teckzuno.com", roles = {"ADMIN"})
    void adminCancellingOrderRestoresStock() throws Exception {
        Order order = new Order();
        order.setId(55L);
        order.setProductId(10L);
        order.setQuantity(2);
        order.setStatus("Processing");

        Product product = new Product();
        product.setId(10L);
        product.setStockQuantity(3);
        product.setSoldQuantity(4);

        when(orderRepository.findById(55L)).thenReturn(Optional.of(order));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/api/admin/orders/55/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Cancelled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Cancelled"));

        assertEquals(5, product.getStockQuantity());
        assertEquals(2, product.getSoldQuantity());
    }
}
