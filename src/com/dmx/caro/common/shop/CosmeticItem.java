package com.dmx.caro.common.shop;

/**
 * Mot vat pham trong cua hang. {@code imageFile} la ten file PNG nam trong thu muc
 * {@code assets/skins/}; neu rong thi vat pham duoc ve bang Java2D (skin vector).
 */
public record CosmeticItem(
        String id,
        String displayName,
        CosmeticType type,
        int price,
        String imageFile) {

    /** Vat pham mac dinh (gia 0) ma moi nguoi choi so huu ngay tu dau. */
    public boolean isDefault() {
        return price <= 0;
    }

    /** True neu skin nay dung anh PNG tai tu internet thay vi ve bang Java2D. */
    public boolean hasImage() {
        return imageFile != null && !imageFile.isBlank();
    }
}
