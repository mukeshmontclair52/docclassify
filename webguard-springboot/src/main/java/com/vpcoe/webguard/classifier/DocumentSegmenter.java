package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Groups per-page classification results into document segments.
 *
 * Algorithm:
 * 1. Pages with confidence < MIN_PAGE_CONFIDENCE are "orphan" pages — they get
 *    their own single-page segment of category "unclassified".
 * 2. Consecutive pages with the same category are merged into one segment,
 *    UNLESS a strong boundary signal is detected (e.g. MRZ line, "Account Statement",
 *    "Form W-2" header) on a page that disagrees with the current segment.
 * 3. A single weak page (confidence < MERGE_THRESHOLD) surrounded by pages of a
 *    different category on both sides is absorbed into the stronger neighbour.
 * 4. Segment confidence = weighted average: first page gets 2x weight (title/header
 *    pages are most indicative).
 */
@Component
public class DocumentSegmenter {

    // Page confidence below this -> treat as "unclassified" / separator
    private static final double MIN_PAGE_CONFIDENCE = 0.20;

    // A page below this confidence can be absorbed into a neighbour segment
    private static final double MERGE_THRESHOLD = 0.35;

    // Signals that strongly indicate a NEW document starting on this page
    private static final Set<String> BOUNDARY_SIGNALS = new HashSet<>(Arrays.asList(
            "MRZ_LINE_1", "MRZ_LINE_2", "PASSPORT_HEADER",
            "BANK_STATEMENT_HEADER", "ACCOUNT_STATEMENT_HEADER",
            "W2_FORM_HEADER", "TAX_RETURN_HEADER",
            "LOAN_APPLICATION_HEADER", "MORTGAGE_APPLICATION_HEADER",
            "KYC_HEADER", "ACCOUNT_OPENING_HEADER", "INVESTMENT_HEADER",
            "GOVERNMENT_ID_HEADER"
    ));

    /**
     * Segment a list of per-page results into document segments.
     */
    public List<DocumentSegment> segment(List<PageClassificationResult> pages) {
        if (pages == null || pages.isEmpty()) return Collections.emptyList();

        // Step 1: assign working category to each page (null if unclassified)
        List<String> workingCats = new ArrayList<>();
        for (PageClassificationResult p : pages) {
            if (p.isScanned() || p.getConfidence() < MIN_PAGE_CONFIDENCE) {
                workingCats.add("unclassified");
            } else {
                workingCats.add(p.getCategory());
            }
        }

        // Step 2: merge weak single pages into neighbour if same on both sides
        for (int i = 1; i < workingCats.size() - 1; i++) {
            PageClassificationResult p = pages.get(i);
            if (p.getConfidence() < MERGE_THRESHOLD && !p.isScanned()) {
                String prev = workingCats.get(i - 1);
                String next = workingCats.get(i + 1);
                if (prev != null && prev.equals(next) && !prev.equals("unclassified")) {
                    workingCats.set(i, prev);
                }
            }
        }

        // Step 3: build raw segments by grouping consecutive same-category pages
        // But force a boundary if a strong boundary signal appears with a DIFFERENT category
        List<DocumentSegment> segments = new ArrayList<>();
        int start = 0;
        while (start < pages.size()) {
            String cat = workingCats.get(start);
            int end = start;
            while (end + 1 < pages.size()) {
                String nextCat = workingCats.get(end + 1);
                if (!nextCat.equals(cat)) break;
                // Also break if the next page has a strong boundary signal indicating a new doc
                PageClassificationResult nextPage = pages.get(end + 1);
                if (hasBoundarySignal(nextPage) && !nextPage.getCategory().equals(cat)) break;
                end++;
            }

            DocumentSegment seg = buildSegment(pages, workingCats, start, end, segments.size());
            segments.add(seg);
            start = end + 1;
        }

        return segments;
    }

    private boolean hasBoundarySignal(PageClassificationResult page) {
        if (page.getSignals() == null) return false;
        for (DocumentSignal s : page.getSignals()) {
            if (BOUNDARY_SIGNALS.contains(s.getName()) && s.getWeight() >= 0.85) {
                return true;
            }
        }
        return false;
    }

    private DocumentSegment buildSegment(List<PageClassificationResult> allPages,
                                          List<String> workingCats,
                                          int start, int end, int idx) {
        DocumentSegment seg = new DocumentSegment();
        seg.setSegmentIndex(idx);
        seg.setCategory(workingCats.get(start));
        seg.setStartPage(allPages.get(start).getPageNumber());
        seg.setEndPage(allPages.get(end).getPageNumber());

        List<PageClassificationResult> segPages = new ArrayList<>();
        for (int i = start; i <= end; i++) segPages.add(allPages.get(i));
        seg.setPages(segPages);

        // Weighted confidence: first page gets 2x weight
        double weightedSum = 0, totalWeight = 0;
        for (int i = 0; i < segPages.size(); i++) {
            double w = i == 0 ? 2.0 : 1.0;
            weightedSum += segPages.get(i).getConfidence() * w;
            totalWeight += w;
        }
        double avgConf = totalWeight > 0 ? weightedSum / totalWeight : 0;
        seg.setConfidence(avgConf);
        seg.setConfidenceLevel(avgConf >= 0.5 ? "HIGH" : avgConf >= 0.25 ? "MEDIUM" : "LOW");

        // Collect unique entity types
        Set<String> entityTypes = new LinkedHashSet<>();
        Set<String> signalNames = new LinkedHashSet<>();
        StringBuilder snippetBuf = new StringBuilder();

        for (PageClassificationResult p : segPages) {
            if (p.getEntities() != null)
                p.getEntities().forEach(e -> entityTypes.add(e.getType().name()));
            if (p.getSignals() != null)
                p.getSignals().stream().limit(3).forEach(s -> signalNames.add(s.getName()));
            if (snippetBuf.length() < 300 && p.getRawText() != null) {
                snippetBuf.append(p.getRawText(), 0, Math.min(p.getRawText().length(), 150));
                snippetBuf.append(" ");
            }
        }

        seg.setEntityTypes(new ArrayList<>(entityTypes));
        seg.setTopSignals(new ArrayList<>(signalNames));
        String snippetStr = snippetBuf.toString().trim();
        seg.setSnippet(snippetStr.length() > 300 ? snippetStr.substring(0, 300) : snippetStr);

        return seg;
    }
}
