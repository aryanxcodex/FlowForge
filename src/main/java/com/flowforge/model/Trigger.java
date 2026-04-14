package com.flowforge.model;

import jakarta.persistence.*;

@Entity
@Table(name = "triggers")
public class Trigger extends BaseEntity {

    private String type;

    @Column(columnDefinition = "TEXT")
    private String configJson;

    @OneToOne
    @JoinColumn(name = "workflow_id")
    private Workflow workflow;

    // getters + setters
}