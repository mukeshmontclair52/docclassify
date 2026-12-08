package com.vpcoe.webguard.repository;

import com.vpcoe.webguard.model.TrainingDocument;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TrainingDocumentRepository extends JpaRepository<TrainingDocument, Long> {
    List<TrainingDocument> findByCategoryName(String categoryName);
    long countByCategoryName(String categoryName);
    boolean existsByFilenameAndCategoryName(String filename, String categoryName);
    @Transactional
    void deleteByCategoryNameIn(Collection<String> categoryNames);
}
