package com.vpcoe.webguard.config;

import com.vpcoe.webguard.bayesian.DocumentBayesianManager;
import com.vpcoe.webguard.model.DocumentCategory;
import com.vpcoe.webguard.repository.DocumentCategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;

@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final DocumentCategoryRepository documentCategoryRepository;
    private final DocumentBayesianManager documentBayesianManager;

    @Value("${doc.classifier.training-dir}")
    private String trainingDir;

    public DataInitializer(DocumentCategoryRepository documentCategoryRepository,
                           DocumentBayesianManager documentBayesianManager) {
        this.documentCategoryRepository = documentCategoryRepository;
        this.documentBayesianManager = documentBayesianManager;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean seeded = initDocumentClassifierSeedData();
        if (seeded) {
            log.info("Reloading document Bayesian filters after seeding...");
            documentBayesianManager.loadAllFilters();
            log.info("Document filters ready: {} categories", documentBayesianManager.getFilterCount());
        }
    }

    private boolean initDocumentClassifierSeedData() {
        try {
            Path base = Paths.get(trainingDir);
            Files.createDirectories(base);

            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] seedFiles;
            try {
                seedFiles = resolver.getResources("classpath:doc-training-seed/**/*.txt");
            } catch (IOException e) {
                log.warn("No seed training data found: {}", e.getMessage());
                return false;
            }

            if (seedFiles.length == 0) {
                log.info("No document classifier seed files found, skipping.");
                return false;
            }

            boolean anySeeded = false;
            for (Resource resource : seedFiles) {
                try {
                    String urlPath = resource.getURL().getPath();
                    String categoryName = extractCategoryName(urlPath);
                    String filename = extractFilename(urlPath);
                    if (categoryName == null || filename == null) continue;

                    Path categoryDir = base.resolve(categoryName);
                    Path targetFile = categoryDir.resolve(filename);

                    if (!Files.exists(targetFile)) {
                        Files.createDirectories(categoryDir);
                        try (InputStream in = resource.getInputStream()) {
                            Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
                            log.info("Copied seed file: {}/{}", categoryName, filename);
                            anySeeded = true;
                        }
                    }

                    if (!documentCategoryRepository.existsByName(categoryName)) {
                        documentCategoryRepository.save(new DocumentCategory(categoryName, "Auto-created from seed data"));
                        log.info("Created DocumentCategory: {}", categoryName);
                    }
                } catch (Exception e) {
                    log.warn("Error processing seed resource {}: {}", resource, e.getMessage());
                }
            }
            return anySeeded;
        } catch (IOException e) {
            log.error("Failed to initialize seed data: {}", e.getMessage());
            return false;
        }
    }

    private String extractCategoryName(String urlPath) {
        int idx = urlPath.lastIndexOf("doc-training-seed/");
        if (idx == -1) idx = urlPath.lastIndexOf("doc-training-seed\\");
        if (idx == -1) return null;
        String after = urlPath.substring(idx + "doc-training-seed/".length());
        int slash = after.lastIndexOf('/');
        if (slash == -1) slash = after.lastIndexOf('\\');
        if (slash <= 0) return null;
        return after.substring(0, slash);
    }

    private String extractFilename(String urlPath) {
        int slash = urlPath.lastIndexOf('/');
        if (slash == -1) slash = urlPath.lastIndexOf('\\');
        return slash == -1 ? urlPath : urlPath.substring(slash + 1);
    }
}
