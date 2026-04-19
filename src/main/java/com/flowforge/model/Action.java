package com.flowforge.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "actions")
public class Action extends Step {
    // Action-specific properties can go here (if any)
    // Most properties are now in Step.java
}