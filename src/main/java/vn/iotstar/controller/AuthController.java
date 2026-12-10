package vn.iotstar.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.iotstar.dto.ForgotPasswordDTO;
import vn.iotstar.dto.RegisterDTO;
import vn.iotstar.dto.ResetPasswordDTO;
import vn.iotstar.dto.VerifyOtpDTO;
import vn.iotstar.service.AuthService;
import vn.iotstar.service.OtpService;

@Controller
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final OtpService otpService;

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }

    @GetMapping("/register")
    public String register(Model model) {
        model.addAttribute("registerDTO", new RegisterDTO());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute RegisterDTO dto,
                           BindingResult result,
                           RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "auth/register";
        }
        try {
            authService.register(dto);
            String email = dto.getEmail().trim().toLowerCase();
            String localOtp = otpService.consumeLocalPreviewOtp(email);
            if (localOtp != null) {
                redirect.addFlashAttribute("localOtp", localOtp);
            }
            redirect.addFlashAttribute("success", "Đăng ký thành công. Mã OTP đã được gửi tới email của bạn.");
            redirect.addAttribute("email", email);
            return "redirect:/verify-otp";
        } catch (IllegalArgumentException e) {
            result.reject("register.error", e.getMessage());
            return "auth/register";
        }
    }

    @GetMapping("/verify-otp")
    public String verifyPage(@RequestParam(required = false) String email, Model model) {
        VerifyOtpDTO dto = new VerifyOtpDTO();
        dto.setEmail(email);
        model.addAttribute("verifyOtpDTO", dto);
        return "auth/verify-otp";
    }

    @PostMapping("/verify-otp")
    public String verify(@Valid @ModelAttribute VerifyOtpDTO dto,
                         BindingResult result,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "auth/verify-otp";
        }
        if (!authService.verifyRegister(dto.getEmail(), dto.getOtp())) {
            result.reject("otp.error", "Mã OTP không đúng, đã hết hạn hoặc vượt quá 5 lần thử.");
            return "auth/verify-otp";
        }
        redirect.addFlashAttribute("success", "Xác nhận OTP thành công. Bạn có thể đăng nhập ngay.");
        return "redirect:/login";
    }

    @PostMapping("/resend-register-otp")
    public String resend(@RequestParam String email, RedirectAttributes redirect) {
        try {
            authService.resendRegisterOtp(email);
            String normalized = email.trim().toLowerCase();
            String localOtp = otpService.consumeLocalPreviewOtp(normalized);
            if (localOtp != null) {
                redirect.addFlashAttribute("localOtp", localOtp);
            }
            redirect.addFlashAttribute("success", "Đã gửi lại mã OTP mới.");
            redirect.addAttribute("email", normalized);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addAttribute("email", email);
        }
        return "redirect:/verify-otp";
    }

    @GetMapping("/forgot-password")
    public String forgot(Model model) {
        model.addAttribute("forgotPasswordDTO", new ForgotPasswordDTO());
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgot(@Valid @ModelAttribute ForgotPasswordDTO dto,
                         BindingResult result,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "auth/forgot-password";
        }
        try {
            String email = dto.getEmail().trim().toLowerCase();
            authService.forgotPassword(email);
            String localOtp = otpService.consumeLocalPreviewOtp(email);
            if (localOtp != null) {
                redirect.addFlashAttribute("localOtp", localOtp);
            }
            redirect.addFlashAttribute("email", email);
            redirect.addFlashAttribute("success", "Mã OTP đặt lại mật khẩu đã được gửi tới email.");
            return "redirect:/reset-password";
        } catch (IllegalArgumentException e) {
            result.reject("forgot.error", e.getMessage());
            return "auth/forgot-password";
        }
    }

    @GetMapping("/reset-password")
    public String reset(Model model) {
        ResetPasswordDTO dto = new ResetPasswordDTO();
        Object email = model.asMap().get("email");
        if (email != null) {
            dto.setEmail(email.toString());
        }
        model.addAttribute("resetPasswordDTO", dto);
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String reset(@Valid @ModelAttribute ResetPasswordDTO dto,
                        BindingResult result,
                        @RequestParam(defaultValue = "") String otp,
                        RedirectAttributes redirect) {
        if (dto.getPassword() != null && !dto.getPassword().equals(dto.getConfirmPassword())) {
            result.reject("password.error", "Mật khẩu xác nhận không khớp.");
        }
        if (otp.isBlank() || otp.trim().length() != 6) {
            result.reject("otp.error", "Mã OTP gồm đúng 6 chữ số.");
        }
        if (result.hasErrors()) {
            return "auth/reset-password";
        }
        if (!authService.verifyResetOtp(dto.getEmail(), otp)) {
            result.reject("otp.error", "Mã OTP không hợp lệ hoặc đã hết hạn.");
            return "auth/reset-password";
        }
        authService.resetPassword(dto.getEmail(), dto.getPassword());
        redirect.addFlashAttribute("success", "Đổi mật khẩu thành công. Hãy đăng nhập bằng mật khẩu mới.");
        return "redirect:/login";
    }
}
