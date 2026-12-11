package com.hotel.hotel_reservation_system.util;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import com.hotel.hotel_reservation_system.exception.BadRequestException;

public final class PhoneUtil {
    private static final PhoneNumberUtil UTIL = PhoneNumberUtil.getInstance();

    private PhoneUtil() {}

    public static String normalizeToE164(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new BadRequestException("Phone number is required");
        }
        String raw = phone.replaceAll("[\\s().-]", "").trim();
        try {
            Phonenumber.PhoneNumber parsed = raw.startsWith("+") ? UTIL.parse(raw, null) : UTIL.parse(raw, "KH");
            if (!UTIL.isValidNumber(parsed)) {
                throw new BadRequestException("Invalid phone number");
            }
            return UTIL.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164);
        } catch (NumberParseException e) {
            throw new BadRequestException("Invalid phone number");
        }
    }

}
