package com.flowforge.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "connections")
public class Connection extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String appKey;

    @Column(nullable = false)
    private String key; // Identifier for the connection

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.flowforge.model.converter.DataEncryptionConverter.class)
    private String data; // This will be encrypted at rest

    @Convert(converter = com.flowforge.model.converter.DataEncryptionConverter.class)
    private String refreshData;
}
