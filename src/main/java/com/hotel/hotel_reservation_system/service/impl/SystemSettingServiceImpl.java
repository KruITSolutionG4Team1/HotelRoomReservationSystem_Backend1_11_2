package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.MailgunProperties;
import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.dto.response.system.EmailConfigStatusResponse;
import com.hotel.hotel_reservation_system.dto.response.system.PaymentConfigStatusResponse;
import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingResponse;
import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingsResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.SystemSetting;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.SystemSettingRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.SystemSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemSettingServiceImpl implements SystemSettingService {

    private static final List<String> SENSITIVE_KEY_TOKENS = List.of(
            "password", "secret", "token", "api-key", "apikey", "credential", "private");

    private final SystemSettingRepository systemSettingRepository;
    private final MailgunProperties mailgunProperties;
    private final PaymentProperties paymentProperties;
    private final NLBankProperties nlBankProperties;
    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public SystemSettingsResponse getAll() {
        List<SystemSettingResponse> settings = systemSettingRepository.findAll().stream()
                .map(SystemSettingResponse::from)
                .toList();
        return new SystemSettingsResponse(
                settings,
                new EmailConfigStatusResponse(
                        mailgunProperties.isEnabled(),
                        mailgunProperties.isEnabledAndConfigured(),
                        "mailgun"),
                new PaymentConfigStatusResponse(
                        paymentProperties.getMaxPaymentAmount(),
                        paymentProperties.getSimulationMode().name(),
                        paymentProperties.getSimulationDelayMs(),
                        paymentProperties.getReceiptPrefix(),
                        paymentProperties.getRefundReferencePrefix(),
                        paymentProperties.getSimulationReferencePrefix(),
                        nlBankProperties.isEnabled() && nlBankProperties.isConfigured())
        );
    }

    @Override
    @Transactional
    public SystemSettingResponse update(String settingKey, Map<String, Object> settingValue) {
        if (settingKey == null || settingKey.isBlank()) {
            throw new BadRequestException("Setting key is required");
        }
        String normalizedKey = settingKey.trim();
        String lowerKey = normalizedKey.toLowerCase(Locale.ROOT);
        for (String token : SENSITIVE_KEY_TOKENS) {
            if (lowerKey.contains(token)) {
                throw new BadRequestException("Settings with sensitive keys cannot be updated through this API");
            }
        }
        SystemSetting setting = systemSettingRepository.findBySettingKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("System setting not found"));

        Map<String, Object> oldValues = setting.getSettingValue() != null
                ? new java.util.HashMap<>(setting.getSettingValue())
                : new java.util.HashMap<>();
        User actor = resolveCurrentActor();
        setting.setSettingValue(new java.util.HashMap<>(settingValue));
        setting.setUpdatedBy(actor);
        SystemSetting saved = systemSettingRepository.save(setting);
        auditService.record(
                actor,
                "SYSTEM_SETTING_CHANGED",
                "SystemSetting",
                saved.getId(),
                oldValues,
                new java.util.HashMap<>(settingValue),
                "System setting " + normalizedKey + " updated");
        return SystemSettingResponse.from(saved);
    }

    private User resolveCurrentActor() {
        return currentUserProvider.principal()
                .flatMap(principal -> userRepository.findById(principal.getId()))
                .orElse(null);
    }
}
