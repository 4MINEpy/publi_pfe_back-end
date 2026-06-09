package com.tunisys.pfe2026.config;

import java.sql.SQLException;

import org.postgresql.util.PGobject;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class VectorConverter implements AttributeConverter<float[], PGobject> {

    @Override
    public PGobject convertToDatabaseColumn(float[] attribute) {
        if (attribute == null) {
            return null;
        }
        PGobject pgObject = new PGobject();
        pgObject.setType("vector");
        try {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < attribute.length; i++) {
                if (i > 0) sb.append(",");
                sb.append(attribute[i]);
            }
            sb.append("]");
            pgObject.setValue(sb.toString());
        } catch (SQLException e) {
            throw new RuntimeException("Failed to convert embedding to PGobject", e);
        }
        return pgObject;
    }

    @Override
    public float[] convertToEntityAttribute(PGobject dbData) {
        if (dbData == null || dbData.getValue() == null) {
            return null;
        }
        String value = dbData.getValue();
        // Remove brackets: [0.1,0.2,...] -> 0.1,0.2,...
        value = value.substring(1, value.length() - 1);
        String[] parts = value.split(",");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = Float.parseFloat(parts[i].trim());
        }
        return result;
    }
}
