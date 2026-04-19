package com.flowforge.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "executions")
public class Execution extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id", nullable = false)
    private Workflow workflow;

    private String status; // 'running', 'completed', 'failed'
    
    private boolean testRun;

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}