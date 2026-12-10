package vn.iotstar.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.iotstar.entity.Product;
import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    CommandLineRunner seedData(RoleRepository roleRepository,
                               UserRepository userRepository,
                               ProductRepository productRepository,
                               PasswordEncoder passwordEncoder) {
        return args -> {
            Role userRole = roleRepository.findByName("ROLE_USER")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_USER").build()));
            Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_ADMIN").build()));

            User admin = userRepository.findByUsernameIgnoreCase("admin")
                    .orElseGet(() -> userRepository.save(User.builder()
                            .username("admin")
                            .email("admin@hcmute.edu.vn")
                            .password(passwordEncoder.encode("123456"))
                            .fullName("Lê Đàm Nguyên")
                            .images("/images/student-avatar.png")
                            .enabled(true)
                            .role(adminRole)
                            .build()));

            User user01 = userRepository.findByUsernameIgnoreCase("user01")
                    .orElseGet(() -> userRepository.save(User.builder()
                            .username("user01")
                            .email("user01@hcmute.edu.vn")
                            .password(passwordEncoder.encode("123456"))
                            .fullName("Nguyễn Minh Khoa")
                            .images("/images/student-avatar.png")
                            .enabled(true)
                            .role(userRole)
                            .build()));

            userRepository.findByUsernameIgnoreCase("user02")
                    .orElseGet(() -> userRepository.save(User.builder()
                            .username("user02")
                            .email("user02@hcmute.edu.vn")
                            .password(passwordEncoder.encode("123456"))
                            .fullName("Trần Gia Hân")
                            .images("/images/student-avatar.png")
                            .enabled(true)
                            .role(userRole)
                            .build()));

            if (productRepository.count() == 0) {
                List<Product> samples = List.of(
                        Product.builder()
                                .name("iPhone 16 Pro Max 256GB")
                                .description("Chip A18 Pro, khung Titan tự nhiên, camera 48MP zoom quang 5x.")
                                .price(new BigDecimal("34990000"))
                                .imageUrl("/images/products/prod_phone.jpg")
                                .user(admin)
                                .build(),
                        Product.builder()
                                .name("MacBook Pro 14 M4 16GB/512GB")
                                .description("Màn hình Liquid Retina XDR 120Hz, thời lượng pin cả ngày.")
                                .price(new BigDecimal("42990000"))
                                .imageUrl("/images/products/prod_laptop.jpg")
                                .user(admin)
                                .build(),
                        Product.builder()
                                .name("iPad Pro 11 inch M4 Wi-Fi")
                                .description("Màn hình Tandem OLED siêu mỏng, hỗ trợ Apple Pencil Pro.")
                                .price(new BigDecimal("28990000"))
                                .imageUrl("/images/products/prod_tablet.jpg")
                                .user(admin)
                                .build(),
                        Product.builder()
                                .name("Sony WH-1000XM5 Wireless")
                                .description("Tai nghe chống ồn chủ động cao cấp, âm thanh Hi-Res LDAC.")
                                .price(new BigDecimal("7490000"))
                                .imageUrl("/images/products/prod_audio.jpg")
                                .user(admin)
                                .build(),
                        Product.builder()
                                .name("Apple Watch Ultra 2 Titanium")
                                .description("Màn hình 3000 nits, GPS băng tần kép, chống nước 100m.")
                                .price(new BigDecimal("21990000"))
                                .imageUrl("/images/products/prod_watch.jpg")
                                .user(user01)
                                .build(),
                        Product.builder()
                                .name("Sony Alpha A7 IV Kit 28-70mm")
                                .description("Cảm biến Full-frame 33MP, quay video 4K 60fps 10-bit.")
                                .price(new BigDecimal("54990000"))
                                .imageUrl("/images/products/prod_camera.jpg")
                                .user(user01)
                                .build(),
                        Product.builder()
                                .name("LG UltraFine 27 4K IPS USB-C")
                                .description("Độ phân giải 3840x2160, chuẩn màu 99% sRGB, sạc PD 90W.")
                                .price(new BigDecimal("11490000"))
                                .imageUrl("/images/products/prod_monitor.jpg")
                                .user(user01)
                                .build(),
                        Product.builder()
                                .name("ASUS RT-AX86U Pro Wi-Fi 6")
                                .description("Router băng tần kép AX5700, cổng 2.5G, ổn định cho nhiều thiết bị.")
                                .price(new BigDecimal("5290000"))
                                .imageUrl("/images/products/prod_wifi.jpg")
                                .user(user01)
                                .build()
                );
                productRepository.saveAll(samples);
            }
        };
    }
}
