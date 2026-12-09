package com.warzation.domain.economy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Ícone escolhido pelo dono da fábrica, já reduzido pelo navegador. */
@Entity
@Table(name = "factory_icons")
public class FactoryIcon {

    @Id
    @Column(name = "factory_id", nullable = false, length = 36)
    private String factoryId;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(name = "data", nullable = false)
    private byte[] data;

    protected FactoryIcon() {
    }

    public FactoryIcon(String factoryId) {
        this.factoryId = factoryId;
    }

    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }

    public String getFactoryId() {
        return factoryId;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }
}
