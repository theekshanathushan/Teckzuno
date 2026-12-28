package com.teckzun.ebusiness;

import com.teckzun.ebusiness.config.AppConfig;
import com.teckzun.ebusiness.config.AuthRateLimitingFilter;
import com.teckzun.ebusiness.config.GlobalExceptionHandler;
import com.teckzun.ebusiness.config.JwtAuthenticationFilter;
import com.teckzun.ebusiness.config.JwtUtils;
import com.teckzun.ebusiness.config.SecurityConfig;
import com.teckzun.ebusiness.controller.AdminCustomerController;
import com.teckzun.ebusiness.controller.AuthController;
import com.teckzun.ebusiness.controller.OrderController;
import com.teckzun.ebusiness.controller.ProductController;
import com.teckzun.ebusiness.model.User;
import com.teckzun.ebusiness.repository.OrderRepository;
import com.teckzun.ebusiness.repository.ProductRepository;
import com.teckzun.ebusiness.repository.UserRepository;
import com.teckzun.ebusiness.service.CustomUserDetailsService;
import com.teckzun.ebusiness.service.OrderService;
import com.teckzun.ebusiness.service.ProductService;
import com.teckzun.ebusiness.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AuthController.class,
        AdminCustomerController.class,
        OrderController.class,
        ProductController.class
})
@Import({
        SecurityConfig.class,
        AppConfig.class,
        JwtAuthenticationFilter.class,
        JwtUtils.class,
        AuthRateLimitingFilter.class,
        GlobalExceptionHandler.class,
        OrderService.class
})
@TestPropertySource(properties = {
        "app.jwtSecret=TE9DQUxfREVWX0pXVF9TRUNSRVRfS0VZX0NIQU5HRV9JTl9QUk9EVUNUSU9OXzEyMzQ1Njc4OTA=",
        "app.jwtExpirationMs=60000",
        "app.auth.rateLimitPerMinute=3"
})
class Phase2SecurityHardeningTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private AuthRateLimitingFilter rateLimitingFilter;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private ProductRepository productRepository;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetRateLimiter() {
        rateLimitingFilter.clearCounters();
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void adminCustomersEndpointNeverLeaksPasswordHash() throws Exception {
        User customer = new User();
        customer.setId(5L);
        customer.setEmail("alice@example.com");
        customer.setFullName("Alice");
        customer.setPassword("$2a$10$secretbcryptHashShouldNeverLeak");
        customer.setRoles(Set.of("ROLE_USER"));
        customer.setEnabled(true);

        when(userRepository.findAll()).thenReturn(List.of(customer));
        when(userRepository.findById(5L)).thenReturn(Optional.of(customer));

        mockMvc.perform(get("/api/admin/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("alice@example.com"))
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mockMvc.perform(get("/api/admin/customers/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void adminCannotDisableOrDeleteAdminAccount() throws Exception {
        User adminUser = new User();
        adminUser.setId(1L);
        adminUser.setEmail("superadmin@example.com");
        adminUser.setRoles(Set.of("ROLE_ADMIN"));
        adminUser.setEnabled(true);

        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));

        mockMvc.perform(patch("/api/admin/customers/1/status"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/customers/1"))
                .andExpect(status().isForbidden());

        verify(userRepository, never()).deleteById(1L);
    }

    @Test
    void disabledUserJwtIsRejected() throws Exception {
        UserDetails disabledUser = new org.springframework.security.core.userdetails.User(
                "banned@example.com",
                "encoded-pass",
                false, // disabled
                true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        String validSignedToken = jwtUtils.generateToken(disabledUser);
        when(customUserDetailsService.loadUserByUsername("banned@example.com")).thenReturn(disabledUser);

        mockMvc.perform(get("/api/orders/user/10")
                        .header("Authorization", "Bearer " + validSignedToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void registerRejectsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void createProductRejectsNegativePriceAndStock() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phone\",\"price\":-50,\"stockQuantity\":-2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stockQuantity").exists());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    void uploadImageRejectsSvgAndSpoofedContentTypeAndAcceptsValidPng() throws Exception {
        MockMultipartFile svgFile = new MockMultipartFile(
                "file", "evil.svg", "image/svg+xml",
                "<svg onload=alert(1)></svg>".getBytes()
        );
        mockMvc.perform(multipart("/api/products/upload").file(svgFile))
                .andExpect(status().isBadRequest());

        MockMultipartFile spoofedPng = new MockMultipartFile(
                "file", "fake.png", "image/png",
                "not actually a png file content".getBytes()
        );
        mockMvc.perform(multipart("/api/products/upload").file(spoofedPng))
                .andExpect(status().isBadRequest());

        byte[] validPngBytes = new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
        };
        MockMultipartFile realPng = new MockMultipartFile(
                "file", "good.png", "image/png", validPngBytes
        );
        mockMvc.perform(multipart("/api/products/upload").file(realPng))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").exists());
    }

    @Test
    void authEndpointEnforcesRateLimit() throws Exception {
        String invalidPayload = "{\"email\":\"bad\",\"password\":\"\"}";

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", "203.0.113.42")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidPayload))
                    .andExpect(status().isBadRequest());
        }

        // 4th request within the same minute from same IP must be blocked with 429
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isTooManyRequests());
    }
}
