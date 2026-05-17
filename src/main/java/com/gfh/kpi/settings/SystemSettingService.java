package com.gfh.kpi.settings;

import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to {@code system_settings} with typed accessors. */
@Service
public class SystemSettingService {

    private final SystemSettingRepository repository;

    public SystemSettingService(SystemSettingRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public String getString(String key) {
        return repository.findByKey(key)
                .map(SystemSetting::getValue)
                .orElseThrow(() -> new ApiException(ErrorCode.INTERNAL_ERROR,
                        java.util.Map.of("missingSetting", key)));
    }

    @Transactional(readOnly = true)
    public int getInt(String key) {
        return Integer.parseInt(getString(key));
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int defaultValue) {
        return repository.findByKey(key)
                .map(s -> Integer.parseInt(s.getValue()))
                .orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public boolean getBoolean(String key) {
        return Boolean.parseBoolean(getString(key));
    }

    @Transactional(readOnly = true)
    public BigDecimal getDecimal(String key) {
        return new BigDecimal(getString(key));
    }
}
