package com.vpcoe.webguard.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Extracts plain text from various document formats (PDF, DOCX, DOC, TXT).
 */
@Service
public class DocumentParserService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentParserService.class);

    /**
     * Extract text from a PDF file using Apache PDFBox.
     */
    public String extractFromPdf(InputStream is) throws IOException {
        byte[] bytes = is.readAllBytes();
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(doc);
        }
    }

    /**
     * Extract text from a DOCX file using Apache POI XWPFDocument.
     */
    public String extractFromDocx(InputStream is) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }

    /**
     * Extract text from a legacy .doc file using Apache POI HWPFDocument.
     */
    public String extractFromDoc(InputStream is) throws IOException {
        try (HWPFDocument doc = new HWPFDocument(is);
             WordExtractor extractor = new WordExtractor(doc)) {
            return extractor.getText();
        }
    }

    /**
     * Extract text from a plain text file.
     */
    public String extractFromTxt(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Main dispatcher: routes to the appropriate extractor based on file extension.
     */
    public String extractText(MultipartFile file) throws IOException {
        String name = file.getOriginalFilename();
        if (name == null) {
            throw new IOException("File has no original filename");
        }
        String lower = name.toLowerCase();
        logger.debug("Extracting text from file: {}", name);
        if (lower.endsWith(".pdf")) {
            return extractFromPdf(file.getInputStream());
        } else if (lower.endsWith(".docx")) {
            return extractFromDocx(file.getInputStream());
        } else if (lower.endsWith(".doc")) {
            return extractFromDoc(file.getInputStream());
        } else {
            return extractFromTxt(file.getInputStream());
        }
    }

    /**
     * Return a normalized file type string based on extension.
     */
    public String getFileType(String filename) {
        if (filename == null) return "TXT";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".pdf"))  return "PDF";
        if (lower.endsWith(".docx")) return "DOCX";
        if (lower.endsWith(".doc"))  return "DOC";
        return "TXT";
    }
}
