package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.BusinessSetting;
import com.group3.company_management.core.repository.BusinessSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Tham số nghiệp vụ Inventra đọc từ bảng business_settings, có giá trị mặc định theo SRS. */
@Component
@RequiredArgsConstructor
public class InventraSettings {

    public static final String NEAR_EXPIRY_DAYS = "inventra.near_expiry_days";
    private static final int DEFAULT_NEAR_EXPIRY_DAYS = 30;

    private final BusinessSettingRepository businessSettingRepository;

    public int nearExpiryDays() {
        return businessSettingRepository.findById(NEAR_EXPIRY_DAYS)
                .map(BusinessSetting::getSettingValue)
                .map(String::trim)
                .filter(value -> value.matches("\\d{1,4}"))
                .map(Integer::parseInt)
                .orElse(DEFAULT_NEAR_EXPIRY_DAYS);
    }
}
