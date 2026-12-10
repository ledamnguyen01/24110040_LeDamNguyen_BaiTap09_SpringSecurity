package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.mapper.UserMapper;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.UserService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private static final String DEFAULT_AVATAR = "/images/student-avatar.png";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper mapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public Page<UserDTO> findAll(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id")
        );
        Page<User> userPage = userRepository.search(keyword == null ? "" : keyword.trim(), pageable);
        List<Long> ids = userPage.getContent().stream().map(User::getId).toList();

        Map<Long, Long> countMap = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : userRepository.countProductsByUserIds(ids)) {
                countMap.put((Long) row[0], ((Number) row[1]).longValue());
            }
        }

        return userPage.map(user -> {
            UserDTO dto = mapper.toDTO(user);
            dto.setProductCount(countMap.getOrDefault(user.getId(), 0L));
            return dto;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public UserDTO findById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));
        UserDTO dto = mapper.toDTO(user);
        dto.setProductCount(userRepository.countProductsByUserId(id));
        return dto;
    }

    @Override
    @Transactional
    public UserDTO create(UserDTO dto) {
        String username = dto.getUsername().trim();
        String email = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new IllegalArgumentException("Username đã tồn tại");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email đã tồn tại");
        }

        User user = mapper.toEntity(dto);
        user.setId(null);
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(dto.getFullName().trim());
        user.setImages(normalizeAvatarUrl(dto.getImages()));

        String roleName = (dto.getRoleName() == null || dto.getRoleName().isBlank())
                ? "ROLE_USER" : dto.getRoleName().trim();
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalArgumentException("Role không tồn tại"));

        user.setRole(role);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setEnabled(dto.isEnabled());
        return mapper.toDTO(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserDTO update(Long id, UserDTO dto, Long currentUserId) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));

        boolean editingSelf = currentUserId != null && currentUserId.equals(id);
        if (editingSelf) {
            if (!dto.isEnabled()) {
                throw new IllegalArgumentException("Không thể tự vô hiệu hóa tài khoản đang đăng nhập");
            }
            if (dto.getRoleName() != null && !dto.getRoleName().isBlank()
                    && !"ROLE_ADMIN".equalsIgnoreCase(dto.getRoleName().trim())) {
                throw new IllegalArgumentException("Không thể tự hạ quyền tài khoản quản trị đang đăng nhập");
            }
        }

        String username = dto.getUsername().trim();
        String email = dto.getEmail().trim().toLowerCase();

        if (!user.getUsername().equalsIgnoreCase(username)
                && userRepository.existsByUsernameIgnoreCase(username)) {
            throw new IllegalArgumentException("Username đã tồn tại");
        }
        if (!user.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email đã tồn tại");
        }

        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(dto.getFullName().trim());
        if (dto.getImages() != null && !dto.getImages().isBlank()) {
            user.setImages(normalizeAvatarUrl(dto.getImages()));
        }
        user.setEnabled(dto.isEnabled());

        if (dto.getRoleName() != null && !dto.getRoleName().isBlank()) {
            Role role = roleRepository.findByName(dto.getRoleName().trim())
                    .orElseThrow(() -> new IllegalArgumentException("Role không tồn tại"));
            user.setRole(role);
        }
        return mapper.toDTO(userRepository.save(user));
    }

    private String normalizeAvatarUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_AVATAR;
        }
        String trimmed = raw.trim();
        if (trimmed.contains("..")) {
            throw new IllegalArgumentException("Đường dẫn ảnh đại diện không hợp lệ");
        }
        String lower = trimmed.toLowerCase();
        boolean valid = lower.startsWith("/images/")
                || lower.startsWith("/uploads/")
                || lower.startsWith("http://")
                || lower.startsWith("https://");
        if (!valid) {
            throw new IllegalArgumentException("Ảnh đại diện chỉ chấp nhận đường dẫn /images/, /uploads/ hoặc http(s)://");
        }
        return trimmed;
    }

    @Override
    @Transactional
    public void delete(Long id, Long currentUserId) {
        if (currentUserId != null && currentUserId.equals(id)) {
            throw new IllegalArgumentException("Không thể xóa tài khoản đang đăng nhập");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));
        long products = userRepository.countProductsByUserId(id);
        if (products > 0) {
            throw new IllegalArgumentException("Không thể xóa user đang có " + products + " sản phẩm");
        }
        userRepository.delete(user);
    }

    @Override
    @Transactional(readOnly = true)
    public long countUsers() {
        return userRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public long countProducts(Long userId) {
        return userRepository.countProductsByUserId(userId);
    }
}
