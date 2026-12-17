package com.example.demo.service;

import com.example.demo.repository.VerificationCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerificationAttemptService {

    private final VerificationCodeRepository verificationCodeRepository;

    public VerificationAttemptService(VerificationCodeRepository verificationCodeRepository) {
        this.verificationCodeRepository = verificationCodeRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailedAttempt(Long codeId, int maxAttempts) {
        return verificationCodeRepository.findById(codeId).map(vc -> {
            int nextAttempts = (vc.getAttempts() != null ? vc.getAttempts() : 0) + 1;
            vc.setAttempts(nextAttempts);
            if (nextAttempts >= maxAttempts) {
                vc.setUsed(true);
            }
            verificationCodeRepository.save(vc);
            return nextAttempts;
        }).orElse(maxAttempts);
    }
}
