package com.flowforge.model;

import jakarta.persistence.*;

@Entity
@Table(name = "actions")
public class Action extends BaseEntity {

    private String type;
    private int actionOrder;

    @Column(columnDefinition = "TEXT")
    private String configJson;

    @ManyToOne
    @JoinColumn(name = "workflow_id")
    private Workflow workflow;

    // getters + setters
}