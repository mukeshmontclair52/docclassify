package com.vpcoe.webguard.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "doc_category")
public class DocumentCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    private String description;

    private boolean active = true;

    private int trainingDocCount = 0;

    private LocalDateTime createdAt;

    public DocumentCategory() {
    }

    public DocumentCategory(String name, String description) {
        this.name = name;
        this.description = description;
        this.active = true;
        this.trainingDocCount = 0;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getTrainingDocCount() { return trainingDocCount; }
    public void setTrainingDocCount(int trainingDocCount) { this.trainingDocCount = trainingDocCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
