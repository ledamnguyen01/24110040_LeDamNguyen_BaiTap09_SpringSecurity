package vn.iotstar.service;

public interface EmailService {
    boolean isSmtpConfigured();

    void sendOtp(String email, String otp, String subject);
}
