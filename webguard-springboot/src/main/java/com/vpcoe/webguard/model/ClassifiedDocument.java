package com.vpcoe.webguard.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "classified_document")
public class ClassifiedDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String originalFilename;

    private String fileType;

    private String predictedCategory;

    private double confidence;

    @Column(length = 1000)
    private String extractedTextSnippet;

    private LocalDateTime classifiedAt;

    public ClassifiedDocument() {
    }

    public ClassifiedDocument(String originalFilename, String fileType, String predictedCategory,
                               double confidence, String extractedTextSnippet) {
        this.originalFilename = originalFilename;
        this.fileType = fileType;
        this.predictedCategory = predictedCategory;
        this.confidence = confidence;
        this.extractedTextSnippet = extractedTextSnippet;
        this.classifiedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getPredictedCategory() { return predictedCategory; }
    public void setPredictedCategory(String predictedCategory) { this.predictedCategory = predictedCategory; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public String getExtractedTextSnippet() { return extractedTextSnippet; }
    public void setExtractedTextSnippet(String extractedTextSnippet) { this.extractedTextSnippet = extractedTextSnippet; }

    public LocalDateTime getClassifiedAt() { return classifiedAt; }
    public void setClassifiedAt(LocalDateTime classifiedAt) { this.classifiedAt = classifiedAt; }
}
