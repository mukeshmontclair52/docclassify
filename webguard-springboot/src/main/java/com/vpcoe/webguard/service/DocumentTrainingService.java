package com.vpcoe.webguard.service;

import com.vpcoe.webguard.bayesian.DocumentBayesianManager;
import com.vpcoe.webguard.classifier.EnhancedHybridClassifier;
import com.vpcoe.webguard.model.DocumentCategory;
import com.vpcoe.webguard.model.TrainingDocument;
import com.vpcoe.webguard.repository.DocumentCategoryRepository;
import com.vpcoe.webguard.repository.TrainingDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Manages training documents: upload, categorization, retrain, and deletion.
 */
@Service
public class DocumentTrainingService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentTrainingService.class);

    @Value("${doc.classifier.training-dir}")
    private String trainingDir;

    private final DocumentParserService documentParserService;
    private final DocumentBayesianManager documentBayesianManager;
    private final EnhancedHybridClassifier enhancedHybridClassifier;
    private final TrainingDocumentRepository trainingDocumentRepository;
    private final DocumentCategoryRepository documentCategoryRepository;

    public DocumentTrainingService(DocumentParserService documentParserService,
                                    DocumentBayesianManager documentBayesianManager,
                                    EnhancedHybridClassifier enhancedHybridClassifier,
                                    TrainingDocumentRepository trainingDocumentRepository,
                                    DocumentCategoryRepository documentCategoryRepository) {
        this.documentParserService = documentParserService;
        this.documentBayesianManager = documentBayesianManager;
        this.enhancedHybridClassifier = enhancedHybridClassifier;
        this.trainingDocumentRepository = trainingDocumentRepository;
        this.documentCategoryRepository = documentCategoryRepository;
    }

    /**
     * Upload a training document for a category.
     * Saves file to disk, persists DB record, trains the Bayesian filter,
     * and updates the category's training doc count.
     */
    public void uploadTrainingDocument(String categoryName, MultipartFile file) throws IOException {
        // 1. Ensure category exists
        if (!documentCategoryRepository.existsByName(categoryName)) {
            throw new IllegalArgumentException("Category not found: " + categoryName);
        }

        // 2. Save file to trainingDir/categoryName/filename
        Path categoryDir = Paths.get(trainingDir, categoryName);
        Files.createDirectories(categoryDir);

        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            filename = "doc_" + System.currentTimeMillis();
        }
        // Sanitize filename
        filename = filename.replaceAll("[^a-zA-Z0-9._\\-]", "_");
        Path targetPath = categoryDir.resolve(filename);
        Files.write(targetPath, file.getBytes(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

        // 3. Save TrainingDocument record to DB
        TrainingDocument trainingDoc = new TrainingDocument(filename, categoryName, targetPath.toString());
        trainingDocumentRepository.save(trainingDoc);

        // 4. Extract text and train Bayesian filter + EnhancedHybridClassifier
        String text = documentParserService.extractText(file);
        documentBayesianManager.trainCategory(categoryName, text);
        enhancedHybridClassifier.trainOnDocument(categoryName, text, text);

        // 5. Update DocumentCategory.trainingDocCount
        documentCategoryRepository.findByName(categoryName).ifPresent(cat -> {
            cat.setTrainingDocCount((int) trainingDocumentRepository.countByCategoryName(categoryName));
            documentCategoryRepository.save(cat);
        });

        // 6. Trigger reload of that category filter
        documentBayesianManager.reloadCategory(categoryName);

        logger.info("Uploaded training document '{}' for category '{}'", filename, categoryName);
    }

    /**
     * Create a new document category with its folder on disk.
     */
    public DocumentCategory createCategory(String name, String description) throws IOException {
        if (documentCategoryRepository.existsByName(name)) {
            throw new IllegalArgumentException("Category already exists: " + name);
        }
        // Create folder
        Path categoryDir = Paths.get(trainingDir, name);
        Files.createDirectories(categoryDir);

        DocumentCategory category = new DocumentCategory(name, description);
        DocumentCategory saved = documentCategoryRepository.save(category);
        logger.info("Created document category '{}' at {}", name, categoryDir);
        return saved;
    }

    /**
     * Delete a training document: remove file from disk, delete DB record,
     * update category count, and retrain that category filter.
     */
    public void deleteTrainingDocument(Long id) throws IOException {
        TrainingDocument doc = trainingDocumentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Training document not found: " + id));

        String categoryName = doc.getCategoryName();

        // Delete file from disk
        Path filePath = Paths.get(doc.getFilePath());
        if (Files.exists(filePath)) {
            Files.delete(filePath);
        }

        // Delete DB record
        trainingDocumentRepository.deleteById(id);

        // Update category count
        documentCategoryRepository.findByName(categoryName).ifPresent(cat -> {
            cat.setTrainingDocCount((int) trainingDocumentRepository.countByCategoryName(categoryName));
            documentCategoryRepository.save(cat);
        });

        // Retrain that category from scratch
        documentBayesianManager.reloadCategory(categoryName);

        logger.info("Deleted training document id={} from category '{}'", id, categoryName);
    }

    /**
     * Delete a category and all its training documents.
     */
    public void deleteCategory(Long id) throws IOException {
        DocumentCategory category = documentCategoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found: " + id));

        String name = category.getName();

        // Delete all training docs for this category
        List<TrainingDocument> docs = trainingDocumentRepository.findByCategoryName(name);
        for (TrainingDocument doc : docs) {
            Path filePath = Paths.get(doc.getFilePath());
            if (Files.exists(filePath)) {
                Files.delete(filePath);
            }
        }
        trainingDocumentRepository.deleteByCategoryNameIn(List.of(name));

        // Remove folder if empty
        Path categoryDir = Paths.get(trainingDir, name);
        if (Files.exists(categoryDir)) {
            try {
                Files.deleteIfExists(categoryDir);
            } catch (DirectoryNotEmptyException e) {
                logger.warn("Category directory not empty after deleting docs, skipping folder delete: {}", categoryDir);
            }
        }

        documentCategoryRepository.deleteById(id);
        logger.info("Deleted document category '{}'", name);
    }

    /**
     * Retrain all category filters from scratch by re-reading all disk files.
     */
    public void retrainAll() {
        logger.info("Retraining all document category filters...");
        documentBayesianManager.loadAllFilters();

        // Sync training doc counts in DB
        List<DocumentCategory> categories = documentCategoryRepository.findAll();
        for (DocumentCategory cat : categories) {
            long count = trainingDocumentRepository.countByCategoryName(cat.getName());
            cat.setTrainingDocCount((int) count);
            documentCategoryRepository.save(cat);
        }
        logger.info("Retrain complete for {} categories", documentBayesianManager.getFilterCount());
    }

    public List<TrainingDocument> getTrainingDocuments(String categoryName) {
        return trainingDocumentRepository.findByCategoryName(categoryName);
    }

    public List<DocumentCategory> getAllCategories() {
        return documentCategoryRepository.findAll();
    }
}
