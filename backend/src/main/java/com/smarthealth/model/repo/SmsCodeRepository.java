package com.smarthealth.model.repo;

import com.smarthealth.model.SmsCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SmsCodeRepository extends JpaRepository<SmsCode, Long> {
    Optional<SmsCode> findTopByPhoneHashOrderByCreatedAtDesc(String phoneHash);
}
