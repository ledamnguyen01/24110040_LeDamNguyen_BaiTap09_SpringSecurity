package vn.iotstar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.mapper.UserMapper;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailLoginSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserMapper userMapper;

    private User adminUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        roleRepository.deleteAll();

        Role adminRole = roleRepository.save(new Role("ADMIN"));
        Role userRole = roleRepository.save(new Role("USER"));

        adminUser = new User();
        adminUser.setEmail("admin@hcmute.edu.vn");
        adminUser.setFullName("Lê Đàm Nguyên");
        adminUser.setPassword(passwordEncoder.encode("123456"));
        adminUser.setRole(adminRole);
        adminUser.setEnabled(true);
        adminUser = userRepository.save(adminUser);

        User normalUser = new User();
        normalUser.setEmail("user01@hcmute.edu.vn");
        normalUser.setFullName("Nguyễn Minh Khoa");
        normalUser.setPassword(passwordEncoder.encode("123456"));
        normalUser.setRole(userRole);
        normalUser.setEnabled(true);
        userRepository.save(normalUser);

        User disabledUser = new User();
        disabledUser.setEmail("locked@hcmute.edu.vn");
        disabledUser.setFullName("Locked Account");
        disabledUser.setPassword(passwordEncoder.encode("123456"));
        disabledUser.setRole(userRole);
        disabledUser.setEnabled(false);
        userRepository.save(disabledUser);
    }

    @Test
    void mapStructMapsUserToDto() {
        UserDTO dto = userMapper.toDto(adminUser);
        assertThat(dto.getEmail()).isEqualTo("admin@hcmute.edu.vn");
        assertThat(dto.getFullName()).isEqualTo("Lê Đàm Nguyên");
        assertThat(dto.getRoleName()).isEqualTo("ADMIN");
        assertThat(dto.getRoleId()).isEqualTo(adminUser.getRole().getId());
    }

    @Test
    void adminLoginRedirectsToDashboard() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "admin@hcmute.edu.vn")
                        .param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void userLoginRedirectsToHomeAndCannotOpenDashboard() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "user01@hcmute.edu.vn")
                        .param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/dashboard").with(user("user01@hcmute.edu.vn").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void dashboardShowsAdminEmailInHeader() throws Exception {
        mockMvc.perform(get("/dashboard").with(user("admin@hcmute.edu.vn").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admin@hcmute.edu.vn")))
                .andExpect(content().string(containsString("Lê Đàm Nguyên")));
    }

    @Test
    void wrongPasswordAndDisabledUserAreRejected() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "admin@hcmute.edu.vn")
                        .param("password", "wrongpass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "locked@hcmute.edu.vn")
                        .param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));
    }
}
