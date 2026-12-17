package com.example.demo.repository;

import com.example.demo.model.VerificationCode;
import com.example.demo.model.VerificationPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    Optional<VerificationCode> findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
            String email, VerificationPurpose purpose);

    List<VerificationCode> findByEmailIgnoreCaseAndPurposeAndUsedFalse(
            String email, VerificationPurpose purpose);
}
