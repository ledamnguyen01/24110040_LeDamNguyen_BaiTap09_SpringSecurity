package vn.iotstar.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.service.UserService;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class HomeController {
    private final UserService userService;

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        if (authentication != null && authentication.isAuthenticated()) {
            userService.findByEmail(authentication.getName())
                    .ifPresent(user -> model.addAttribute("currentUser", user));
        }
        return "home";
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        List<UserDTO> users = userService.findAll();
        long adminCount = users.stream().filter(u -> "ADMIN".equalsIgnoreCase(u.getRoleName())).count();
        long userCount = users.stream().filter(u -> "USER".equalsIgnoreCase(u.getRoleName())).count();
        long activeCount = users.stream().filter(UserDTO::isEnabled).count();

        if (authentication != null) {
            userService.findByEmail(authentication.getName())
                    .ifPresent(user -> model.addAttribute("currentUser", user));
        }
        model.addAttribute("users", users);
        model.addAttribute("totalUsers", users.size());
        model.addAttribute("adminCount", adminCount);
        model.addAttribute("userCount", userCount);
        model.addAttribute("activeCount", activeCount);
        return "dashboard";
    }
}
