package com.flowforge.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "triggers")
public class Trigger extends Step {
    
    private String webhookPath;
    
    private String type; // 'polling' or 'webhook'
}