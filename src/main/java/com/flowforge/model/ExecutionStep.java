package com.flowforge.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "execution_steps")
public class ExecutionStep extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", nullable = false)
    private Execution execution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "step_id", nullable = false)
    private Step step;

    private String status; // 'completed', 'failed', 'running'

    @Column(columnDefinition = "TEXT")
    private String inputData; // JSON

    @Column(columnDefinition = "TEXT")
    private String outputData; // JSON

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    
    @Column(columnDefinition = "TEXT")
    private String error;
}
