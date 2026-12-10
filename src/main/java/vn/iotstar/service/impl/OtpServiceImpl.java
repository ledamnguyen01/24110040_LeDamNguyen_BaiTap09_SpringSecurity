package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.iotstar.entity.OtpToken;
import vn.iotstar.repository.OtpTokenRepository;
import vn.iotstar.service.EmailService;
import vn.iotstar.service.OtpService;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class OtpServiceImpl implements OtpService {
    private static final int MAX_ATTEMPTS = 5;
    private static final int OTP_MINUTES = 5;

    private final OtpTokenRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, String> localOtpPreview = new ConcurrentHashMap<>();

    private String generateOtp() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }

    private void send(String rawEmail, String type, String subject) {
        String email = rawEmail.trim().toLowerCase();
        repository.deleteByEmailIgnoreCaseAndType(email, type);

        String otp = generateOtp();
        OtpToken token = OtpToken.builder()
                .email(email)
                .otpHash(passwordEncoder.encode(otp))
                .type(type)
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_MINUTES))
                .attempts(0)
                .used(false)
                .createdAt(LocalDateTime.now())
                .build();
        repository.save(token);

        emailService.sendOtp(email, otp, subject);
        if (!emailService.isSmtpConfigured()) {
            localOtpPreview.put(email, otp);
        } else {
            localOtpPreview.remove(email);
        }
    }

    @Override
    @Transactional
    public void sendRegisterOtp(String email) {
        send(email, "REGISTER", "UTEShop - Mã OTP xác nhận đăng ký tài khoản");
    }

    @Override
    @Transactional
    public void sendResetPasswordOtp(String email) {
        send(email, "RESET_PASSWORD", "UTEShop - Mã OTP đặt lại mật khẩu");
    }

    private boolean verify(String rawEmail, String otp, String type) {
        if (rawEmail == null || otp == null || otp.isBlank()) {
            return false;
        }
        String email = rawEmail.trim().toLowerCase();
        OtpToken token = repository
                .findTopByEmailIgnoreCaseAndTypeAndUsedFalseOrderByCreatedAtDesc(email, type)
                .orElse(null);

        if (token == null || token.getExpiresAt().isBefore(LocalDateTime.now())
                || token.getAttempts() >= MAX_ATTEMPTS) {
            return false;
        }

        token.setAttempts(token.getAttempts() + 1);
        if (!passwordEncoder.matches(otp.trim(), token.getOtpHash())) {
            repository.save(token);
            return false;
        }

        token.setUsed(true);
        repository.save(token);
        localOtpPreview.remove(email);
        return true;
    }

    @Override
    @Transactional
    public boolean verifyRegisterOtp(String email, String otp) {
        return verify(email, otp, "REGISTER");
    }

    @Override
    @Transactional
    public boolean verifyResetPasswordOtp(String email, String otp) {
        return verify(email, otp, "RESET_PASSWORD");
    }

    @Override
    public String consumeLocalPreviewOtp(String email) {
        if (email == null || emailService.isSmtpConfigured()) {
            return null;
        }
        return localOtpPreview.remove(email.trim().toLowerCase());
    }
}
