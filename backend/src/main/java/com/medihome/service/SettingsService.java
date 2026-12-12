package com.medihome.service;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.entity.SiteSetting;
import com.medihome.repository.SiteSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SettingsService {

    private final SiteSettingRepository settingRepository;

    public SettingsService(SiteSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    public Map<String, String> getAllSettings() {
        Map<String, String> map = new LinkedHashMap<>();
        for (SiteSetting s : settingRepository.findAll()) {
            map.put(s.getSettingKey(), s.getSettingValue());
        }
        return map;
    }

    @Transactional
    public Map<String, String> updateSettings(AdminAndChatDtos.SettingsUpdateRequest req) {
        upsert("site_name", req.siteName() != null ? req.siteName() : "MediHome");
        upsert("site_email", req.siteEmail() != null ? req.siteEmail() : "info@medihome.com");
        upsert("site_phone", req.sitePhone() != null ? req.sitePhone() : "+880 1234 567890");
        upsert("site_address", req.siteAddress() != null ? req.siteAddress() : "123 Healthcare Avenue, Dhaka 1205, Bangladesh");
        upsert("bkash_enabled", req.bkash() ? "1" : "0");
        upsert("nagad_enabled", req.nagad() ? "1" : "0");
        upsert("rocket_enabled", req.rocket() ? "1" : "0");
        upsert("cod_enabled", req.cod() ? "1" : "0");
        return getAllSettings();
    }

    private void upsert(String key, String value) {
        SiteSetting setting = settingRepository.findBySettingKey(key).orElseGet(SiteSetting::new);
        setting.setSettingKey(key);
        setting.setSettingValue(value);
        settingRepository.save(setting);
    }
}
