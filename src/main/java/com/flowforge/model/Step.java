package com.flowforge.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "steps")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Step extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id", nullable = false)
    private Workflow workflow;

    @Column(nullable = false)
    private String name;

    private String appKey;

    @Column(name = "step_key")
    private String key;

    @Column(columnDefinition = "TEXT")
    private String parameters; // JSON blob for dynamic configuration

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id")
    private Connection connection;

    @Column(nullable = false)
    private int position;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_step_id")
    private Step parentStep;

    private String status; // 'incomplete', 'completed'
}
