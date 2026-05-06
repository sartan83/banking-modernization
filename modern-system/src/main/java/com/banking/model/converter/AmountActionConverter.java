package com.banking.model.converter;

import com.banking.model.enums.AmountAction;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class AmountActionConverter implements AttributeConverter<AmountAction, String> {

    @Override
    public String convertToDatabaseColumn(AmountAction action) {
        if (action == null) {
            return null;
        }
        return action.getValue();
    }

    @Override
    public AmountAction convertToEntityAttribute(String dbValue) {
        if (dbValue == null || dbValue.isBlank()) {
            return null;
        }
        return AmountAction.fromValue(dbValue);
    }
}
