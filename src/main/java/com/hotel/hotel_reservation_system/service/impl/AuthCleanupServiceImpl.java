package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.repository.EmailOtpCodeRepository;
import com.hotel.hotel_reservation_system.repository.EmailVerificationTokenRepository;
import com.hotel.hotel_reservation_system.repository.PasswordResetTokenRepository;
import com.hotel.hotel_reservation_system.repository.RefreshTokenRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.service.AuthCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class AuthCleanupServiceImpl implements AuthCleanupService {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupServiceImpl.class);

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailOtpCodeRepository emailOtpCodeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final long cleanupUnverifiedAfterHours;
    private final TransactionTemplate transactionTemplate;

    public AuthCleanupServiceImpl(
            UserRepository userRepository,
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            EmailOtpCodeRepository emailOtpCodeRepository,
            RefreshTokenRepository refreshTokenRepository,
            PlatformTransactionManager transactionManager,
            @Value("${app.auth.cleanup-unverified-after-hours:24}") long cleanupUnverifiedAfterHours
    ) {
        this.userRepository = userRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailOtpCodeRepository = emailOtpCodeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.cleanupUnverifiedAfterHours = cleanupUnverifiedAfterHours;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Scheduled(fixedDelayString = "${app.auth.cleanup-fixed-delay-ms:3600000}")
    public void purgeStaleUnverifiedUsers() {
        LocalDateTime now = nowUtc();
        LocalDateTime cutoff = now.minusHours(cleanupUnverifiedAfterHours);

        transactionTemplate.executeWithoutResult(status -> {
            emailVerificationTokenRepository.deleteExpiredOrUsed(now);
            passwordResetTokenRepository.deleteExpiredOrUsed(now);
            emailOtpCodeRepository.deleteExpiredOrUsed(now);
        });

        List<User> stale = userRepository.findByEmailVerifiedFalseAndRoleAndCreatedAtBefore(UserRole.CUSTOMER, cutoff);
        int purged = 0;
        for (User user : stale) {
            try {
                transactionTemplate.executeWithoutResult(status -> deleteUser(user, now));
                purged++;
            } catch (RuntimeException ex) {
                log.warn("Skipped cleanup for unverified user {}: {}", user.getId(), ex.getMessage());
            }
        }
        if (purged > 0) {
            log.info("Purged {} stale unverified customer account(s)", purged);
        }
    }

    private void deleteUser(User user, LocalDateTime now) {
        emailVerificationTokenRepository.deleteByUser(user);
        passwordResetTokenRepository.deleteByUser(user);
        emailOtpCodeRepository.deleteByUser(user);
        refreshTokenRepository.revokeAllActiveByUser(user, now);
        refreshTokenRepository.deleteByUser(user);
        userRepository.delete(user);
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
