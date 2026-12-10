package vn.iotstar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.iotstar.entity.Product;
import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.repository.OtpTokenRepository;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.security.CustomUserDetails;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShopSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OtpTokenRepository otpTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private User user01;
    private Product adminProduct;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        otpTokenRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();

        Role adminRole = roleRepository.save(Role.builder().name("ROLE_ADMIN").build());
        Role userRole = roleRepository.save(Role.builder().name("ROLE_USER").build());

        admin = userRepository.save(User.builder()
                .username("admin")
                .email("admin@hcmute.edu.vn")
                .password(passwordEncoder.encode("123456"))
                .fullName("Lê Đàm Nguyên")
                .images("/images/student-avatar.png")
                .enabled(true)
                .role(adminRole)
                .build());

        user01 = userRepository.save(User.builder()
                .username("user01")
                .email("user01@hcmute.edu.vn")
                .password(passwordEncoder.encode("123456"))
                .fullName("Nguyễn Minh Khoa")
                .images("/images/student-avatar.png")
                .enabled(true)
                .role(userRole)
                .build());

        adminProduct = productRepository.save(Product.builder()
                .name("MacBook Pro M4")
                .description("Laptop mỏng nhẹ")
                .price(new BigDecimal("42990000"))
                .imageUrl("/images/products/prod_laptop.jpg")
                .user(admin)
                .build());
    }

    @Test
    void customLoginSupportsBothUsernameAndEmail() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "user01")
                        .param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "user01@hcmute.edu.vn")
                        .param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lê Đàm Nguyên")))
                .andExpect(content().string(containsString("admin@hcmute.edu.vn")))
                .andExpect(content().string(containsString("ROLE_ADMIN")));
    }

    @Test
    void registerVerifyOtpAndLoginEndToEnd() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "newbie01")
                        .param("email", "newbie01@hcmute.edu.vn")
                        .param("fullName", "Phạm Gia Bảo")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verify-otp?email=newbie01%40hcmute.edu.vn"))
                .andReturn();

        String otp = (String) regResult.getFlashMap().get("localOtp");
        assertThat(otp).isNotNull().hasSize(6);

        // Unverified account cannot log in yet
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "newbie01")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        // Verify with correct OTP
        mockMvc.perform(post("/verify-otp")
                        .with(csrf())
                        .param("email", "newbie01@hcmute.edu.vn")
                        .param("otp", otp))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        // Login now succeeds
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "newbie01@hcmute.edu.vn")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void forgotAndResetPasswordWithOtp() throws Exception {
        MvcResult forgotResult = mockMvc.perform(post("/forgot-password")
                        .with(csrf())
                        .param("email", "user01@hcmute.edu.vn"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reset-password"))
                .andReturn();

        String otp = (String) forgotResult.getFlashMap().get("localOtp");
        assertThat(otp).isNotNull().hasSize(6);

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("email", "user01@hcmute.edu.vn")
                        .param("otp", otp)
                        .param("password", "newpass99")
                        .param("confirmPassword", "newpass99"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "user01")
                        .param("password", "newpass99"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void adminOnlyUsersRouteAndDeleteProtections() throws Exception {
        mockMvc.perform(get("/users").with(user(new CustomUserDetails(user01))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/users").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admin@hcmute.edu.vn")))
                .andExpect(content().string(containsString("user01@hcmute.edu.vn")));

        // Deleting self is blocked with flash error
        mockMvc.perform(post("/users/delete/" + admin.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));
        assertThat(userRepository.existsById(admin.getId())).isTrue();
    }

    @Test
    void productCrudUploadValidationAndOwnershipProtection() throws Exception {
        // Fake image bytes rejected
        MockMultipartFile fakeImage = new MockMultipartFile(
                "image", "evil.jpg", "image/jpeg", "not-an-image".getBytes());
        mockMvc.perform(multipart("/products/create")
                        .file(fakeImage)
                        .with(csrf())
                        .with(user(new CustomUserDetails(user01)))
                        .param("name", "Invalid Product")
                        .param("price", "100000"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());

        // Real PNG upload succeeds
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        MockMultipartFile validPng = new MockMultipartFile(
                "image", "sample.png", "image/png", out.toByteArray());

        mockMvc.perform(multipart("/products/create")
                        .file(validPng)
                        .with(csrf())
                        .with(user(new CustomUserDetails(user01)))
                        .param("name", "iPhone Test")
                        .param("description", "Demo")
                        .param("price", "25000000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));

        Product created = productRepository.findAll().stream()
                .filter(p -> "iPhone Test".equals(p.getName()))
                .findFirst()
                .orElseThrow();
        assertThat(created.getImageUrl()).contains("|local:");
        String localFile = created.getImageUrl().substring(created.getImageUrl().indexOf("|local:") + 7);
        Path savedPath = Paths.get("target/test-uploads").resolve(localFile);
        assertThat(Files.exists(savedPath)).isTrue();

        // user01 cannot edit or delete admin's product
        mockMvc.perform(get("/products/edit/" + adminProduct.getId())
                        .with(user(new CustomUserDetails(user01))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/products/delete/" + adminProduct.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(user01))))
                .andExpect(status().isForbidden());

        // user01 can delete own product and uploaded file is removed after commit
        mockMvc.perform(post("/products/delete/" + created.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(user01))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));
        assertThat(Files.exists(savedPath)).isFalse();
    }

    @Test
    void customUserDetailsEqualityAndSecurityGuardsWork() throws Exception {
        // SessionRegistry principal equality for maximumSessions(1)
        CustomUserDetails p1 = new CustomUserDetails(admin);
        CustomUserDetails p2 = new CustomUserDetails(admin);
        CustomUserDetails p3 = new CustomUserDetails(user01);
        assertThat(p1).isEqualTo(p2).hasSameHashCodeAs(p2);
        assertThat(p1).isNotEqualTo(p3);

        // Admin cannot disable or demote self
        mockMvc.perform(post("/users/edit/" + admin.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin)))
                        .param("username", "admin")
                        .param("email", "admin@hcmute.edu.vn")
                        .param("fullName", "Lê Đàm Nguyên")
                        .param("roleName", "ROLE_USER")
                        .param("enabled", "true"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());

        mockMvc.perform(post("/users/edit/" + admin.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin)))
                        .param("username", "admin")
                        .param("email", "admin@hcmute.edu.vn")
                        .param("fullName", "Lê Đàm Nguyên")
                        .param("roleName", "ROLE_ADMIN")
                        .param("enabled", "false"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());

        // Unsafe avatar URL scheme is rejected
        mockMvc.perform(post("/users/edit/" + user01.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin)))
                        .param("username", "user01")
                        .param("email", "user01@hcmute.edu.vn")
                        .param("fullName", "Nguyễn Minh Khoa")
                        .param("images", "javascript:alert(1)")
                        .param("roleName", "ROLE_USER")
                        .param("enabled", "true"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());

        // Mismatched extension (.html) with WEBP magic bytes is rejected
        byte[] webpMagic = new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
        MockMultipartFile spoofedExt = new MockMultipartFile(
                "image", "shell.html", "image/png", webpMagic);
        mockMvc.perform(multipart("/products/create")
                        .file(spoofedExt)
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin)))
                        .param("name", "Spoofed File")
                        .param("price", "100000"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());

        // Validation error on edit preserves existing product preview image
        mockMvc.perform(multipart("/products/edit/" + adminProduct.getId())
                        .with(csrf())
                        .with(user(new CustomUserDetails(admin)))
                        .param("name", "")
                        .param("price", "42990000"))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors())
                .andExpect(content().string(containsString("/images/products/prod_laptop.jpg")));
    }
}
