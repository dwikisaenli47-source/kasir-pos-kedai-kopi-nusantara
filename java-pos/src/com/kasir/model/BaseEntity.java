package com.kasir.model;

import java.time.Instant;
import java.util.UUID;

public abstract class BaseEntity {
    private String id;
    private Instant createdAt;

    protected BaseEntity() {
        this(UUID.randomUUID().toString(), Instant.now());
    }

    protected BaseEntity(String id, Instant createdAt) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        this.createdAt = (createdAt == null) ? Instant.now() : createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public abstract String getSummary();
}
