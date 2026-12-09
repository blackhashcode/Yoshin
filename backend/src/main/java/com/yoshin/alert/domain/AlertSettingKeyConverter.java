package com.yoshin.alert.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class AlertSettingKeyConverter implements AttributeConverter<AlertSettingKey, String> {

    @Override
    public String convertToDatabaseColumn(AlertSettingKey key) {
        return key == null ? null : key.dbKey();
    }

    @Override
    public AlertSettingKey convertToEntityAttribute(String dbKey) {
        return dbKey == null ? null : AlertSettingKey.fromDbKey(dbKey);
    }
}
