package com.flowforge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "executions")
public class Execution extends BaseEntity {

    @ManyToOne
    @JoinColumn(name = "workflow_id")
    private Workflow workflow;

    private String status;

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    // getters + setters
}