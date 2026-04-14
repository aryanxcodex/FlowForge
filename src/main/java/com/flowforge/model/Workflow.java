package com.flowforge.model;

import jakarta.persistence.*;
import java.util.List;

@Entity
@Table(name = "workflows")
public class Workflow extends BaseEntity {

    private String name;
    private String description;
    private boolean isActive;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @OneToOne(mappedBy = "workflow", cascade = CascadeType.ALL)
    private Trigger trigger;

    @OneToMany(mappedBy = "workflow", cascade = CascadeType.ALL)
    private List<Action> actions;

    // getters + setters
}