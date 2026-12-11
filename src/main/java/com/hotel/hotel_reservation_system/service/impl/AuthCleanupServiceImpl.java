package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.enums.UserRole;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class AuthCleanupServiceImpl implements AuthCleanupService {

    private static final Logger log = LoggerFactory.getLogger(AuthCleanupServiceImpl.class);

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final long cleanupUnverifiedAfterHours;

    public AuthCleanupServiceImpl(
            UserRepository userRepository,
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            RefreshTokenRepository refreshTokenRepository,
            @Value("${app.auth.cleanup-unverified-after-hours:24}") long cleanupUnverifiedAfterHours
    ) {
        this.userRepository = userRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.cleanupUnverifiedAfterHours = cleanupUnverifiedAfterHours;
    }

    @Override
    @Transactional
    @Scheduled(fixedDelayString = "${app.auth.cleanup-fixed-delay-ms:3600000}")
    public void purgeStaleUnverifiedUsers() {
        LocalDateTime now = nowUtc();
        LocalDateTime cutoff = now.minusHours(cleanupUnverifiedAfterHours);

        emailVerificationTokenRepository.deleteExpiredOrUsed(now);
        passwordResetTokenRepository.deleteExpiredOrUsed(now);

        List<User> stale = userRepository.findByEmailVerifiedFalseAndRoleAndCreatedAtBefore(UserRole.CUSTOMER, cutoff);
        for (User user : stale) {
            emailVerificationTokenRepository.deleteByUser(user);
            passwordResetTokenRepository.deleteByUser(user);
            refreshTokenRepository.revokeAllActiveByUser(user, now);
            refreshTokenRepository.deleteByUser(user);
            userRepository.delete(user);
        }
        if (!stale.isEmpty()) {
            log.info("Purged {} stale unverified customer account(s)", stale.size());
        }
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
