package com.dmx.caro.common.shop;

/**
 * Cac loai vat pham trang tri trong cua hang: skin quan X, skin quan O va skin ban co.
 */
public enum CosmeticType {
    X_SKIN,
    O_SKIN,
    BOARD_SKIN;

    public static CosmeticType fromWireValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return CosmeticType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
