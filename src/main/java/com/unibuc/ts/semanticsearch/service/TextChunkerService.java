package com.unibuc.ts.semanticsearch.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class TextChunkerService {

    private static final int START_BOUNDARY_SEARCH_WINDOW = 90;

    public List<TextPiece> piecePages(List<ExtractedPage> pages, int pieceSize, int overlap) {
        List<TextPiece> pieces = new ArrayList<>();
        if (pages == null) return pieces;
        for (ExtractedPage page : pages) {
            pieces.addAll(pieceTextWithPage(page.text(), page.pageNumber(), pieceSize, overlap));
        }
        return pieces;
    }

    private List<TextPiece> pieceTextWithPage(String text, Integer pageNumber, int pieceSize, int overlap) {
        if (text == null || text.isBlank()) return List.of();

        text = text.replaceAll("\\s+", " ").trim();
        List<TextPiece> pieces = new ArrayList<>();

        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + pieceSize, text.length());
            if (end < text.length()) {
                end = moveToNaturalBoundary(text, start, end);
            }
            String content = text.substring(start, end).trim();
            if (!content.isBlank()) pieces.add(new TextPiece(content, pageNumber));
            if (end >= text.length()) break;
            start = moveStartToNaturalBoundary(text, start, end, overlap);
        }

        return pieces;
    }

    private int moveToNaturalBoundary(String text, int start, int preferredEnd) {
        int minEnd = Math.min(text.length(), start + Math.max(1, (preferredEnd - start) / 2));
        for (int i = preferredEnd; i > minEnd; i--) {
            char c = text.charAt(i - 1);
            if (c == '.' || c == '!' || c == '?' || c == '\n') return i;
        }
        for (int i = preferredEnd; i > minEnd; i--) {
            if (Character.isWhitespace(text.charAt(i - 1))) return i;
        }
        return preferredEnd;
    }

    private int moveStartToNaturalBoundary(String text, int prevStart, int prevEnd, int overlap) {
        int preferred = Math.max(prevEnd - overlap, prevStart + 1);
        if (preferred <= 0) return 0;
        int min = Math.max(prevStart + 1, preferred - START_BOUNDARY_SEARCH_WINDOW);
        int max = Math.min(prevEnd, preferred + START_BOUNDARY_SEARCH_WINDOW);
        int s = findSentenceStart(text, preferred, min, max);
        if (s >= 0) return s;
        return moveToWordBoundary(text, preferred, min, max);
    }

    private int findSentenceStart(String text, int preferred, int min, int max) {
        for (int i = preferred; i >= min; i--) {
            if (isSentenceBoundary(text, i)) return skipSeparators(text, i, max);
        }
        for (int i = preferred + 1; i <= max; i++) {
            if (isSentenceBoundary(text, i)) return skipSeparators(text, i, max);
        }
        return -1;
    }

    private boolean isSentenceBoundary(String text, int idx) {
        if (idx <= 0 || idx >= text.length()) return false;
        char prev = text.charAt(idx - 1);
        return (prev == '.' || prev == '!' || prev == '?') && Character.isWhitespace(text.charAt(idx));
    }

    private int moveToWordBoundary(String text, int preferred, int min, int max) {
        int adj = Math.min(preferred, text.length() - 1);
        if (adj > min && adj < text.length()
                && Character.isLetterOrDigit(text.charAt(adj - 1))
                && Character.isLetterOrDigit(text.charAt(adj))) {
            while (adj > min && Character.isLetterOrDigit(text.charAt(adj - 1))) adj--;
            return adj;
        }
        if (adj < text.length() && isOpeningSep(text.charAt(adj))) return skipSeparators(text, adj, max);
        return adj;
    }

    private int skipSeparators(String text, int start, int max) {
        int adj = start;
        while (adj <= Math.min(max, text.length() - 1) && isOpeningSep(text.charAt(adj))) adj++;
        return Math.min(adj, text.length() - 1);
    }

    private boolean isOpeningSep(char c) {
        return Character.isWhitespace(c) || ",.;:!?)]}\"'".indexOf(c) >= 0;
    }
}
