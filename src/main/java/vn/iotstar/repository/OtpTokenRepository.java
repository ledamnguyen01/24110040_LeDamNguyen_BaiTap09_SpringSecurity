package vn.iotstar.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.iotstar.entity.OtpToken;

import java.util.Optional;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {
    Optional<OtpToken> findTopByEmailIgnoreCaseAndTypeAndUsedFalseOrderByCreatedAtDesc(
            String email, String type);

    void deleteByEmailIgnoreCaseAndType(String email, String type);

    Optional<OtpToken> findTopByEmailIgnoreCaseAndTypeOrderByCreatedAtDesc(
            String email, String type);
}
