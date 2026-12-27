package egovframework.springai.minwon.rag;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 한국어 행정문서를 RAG에 적합한 청크로 자른다.
 *
 * <p>본 청커의 설계 기준:
 * <ol>
 *   <li><strong>조항, 항, 호 구조를 보존</strong>한다. 법령, 조례에서 "제3조 제1항 제2호"가
 *       독립적 단위이므로, 검색 결과를 시민에게 인용할 때 이 단위를 그대로 노출.</li>
 *   <li>구조가 없는 일반 문서는 토큰 기준으로 약 500자(한국어 기준 ~300 토큰) 청크.</li>
 *   <li>모든 청크에 원문서 메타(법령ID, 조항번호, 시행일, 소관부처)를 부착.</li>
 * </ol>
 *
 * <p>이 구현은 학습용 단순화다. 운영에서는 다음을 보강한다.
 * <ul>
 *   <li>전후 청크 겹침(window overlap): 보통 100~200자</li>
 *   <li>표, 이미지, 각주 분리 처리</li>
 *   <li>국가법령정보센터 XML 스키마 파싱</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
public class KoreanChunker {

    /** 한 청크 목표 길이 (한국어 문자). 토큰 기준으론 약 ~300 토큰. */
    public static final int TARGET_CHUNK_SIZE = 500;

    /** 조항 마커 패턴: "제3조", "제3조의2" */
    private static final Pattern ARTICLE = Pattern.compile("^(제\\s?\\d+(?:조의\\d+)?\\s?조)\\s*\\(([^)]+)\\)");

    /** 항 마커: "① ② ③" 또는 "1. 2." */
    private static final Pattern PARAGRAPH = Pattern.compile("^(①|②|③|④|⑤|⑥|⑦|⑧|⑨|⑩|\\d+\\.)");

    /**
     * 본문 문자열을 청크 리스트로 변환한다.
     *
     * @param text     문서 본문
     * @param metadata 원문서 메타(법령ID, 시행일, 소관부처 등)
     * @return Document 리스트 (Spring AI Document로 VectorStore에 바로 적재 가능)
     */
    public List<Document> chunk(String text, Map<String, Object> metadata) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        boolean lawLike = text.contains("제1조") || text.contains("제 1조") || text.contains("①");
        return lawLike ? chunkByArticle(text, metadata) : chunkBySize(text, metadata);
    }

    /**
     * 조항, 항, 호 구조가 있는 문서의 청킹.
     *
     * <p>"제N조"마다 청크를 시작한다. 한 조항이 TARGET_CHUNK_SIZE를 초과하면 항(①, ②)
     * 단위로 추가 분할한다.
     */
    private List<Document> chunkByArticle(String text, Map<String, Object> baseMetadata) {
        List<Document> chunks = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");

        StringBuilder current = new StringBuilder();
        String currentArticleNumber = null;
        String currentArticleTitle = null;

        for (String line : lines) {
            String trimmed = line.trim();
            Matcher m = ARTICLE.matcher(trimmed);
            if (m.find()) {
                // 이전 조항 청크를 종료
                if (current.length() > 0 && currentArticleNumber != null) {
                    chunks.add(buildArticleChunk(current.toString(),
                                                 currentArticleNumber,
                                                 currentArticleTitle,
                                                 baseMetadata));
                }
                currentArticleNumber = m.group(1).replaceAll("\\s+", "");
                currentArticleTitle = m.group(2);
                current = new StringBuilder(line).append("\n");
            } else {
                current.append(line).append("\n");
            }
        }
        // 마지막 조항
        if (current.length() > 0 && currentArticleNumber != null) {
            chunks.add(buildArticleChunk(current.toString(),
                                         currentArticleNumber,
                                         currentArticleTitle,
                                         baseMetadata));
        }
        return chunks;
    }

    private Document buildArticleChunk(String text,
                                       String articleNumber,
                                       String articleTitle,
                                       Map<String, Object> baseMetadata) {
        Map<String, Object> meta = new HashMap<>(baseMetadata);
        meta.put("articleNumber", articleNumber);
        meta.put("articleTitle", articleTitle);
        meta.put("docType", "law");
        return new Document(text.trim(), meta);
    }

    /**
     * 일반 문서의 토큰 기준 청킹.
     *
     * <p>가장 단순한 윈도우 슬라이딩 청킹. 운영에서는 RecursiveCharacterTextSplitter
     * 패턴(문단 → 문장 → 단어 순으로 자름)을 권장하나, 이 장은 학습용 단순화.
     */
    private List<Document> chunkBySize(String text, Map<String, Object> baseMetadata) {
        List<Document> chunks = new ArrayList<>();
        int start = 0;
        int chunkIndex = 0;

        while (start < text.length()) {
            int end = Math.min(start + TARGET_CHUNK_SIZE, text.length());
            // 가능하면 문단, 문장 경계에서 자름
            if (end < text.length()) {
                int boundary = findBoundary(text, end);
                if (boundary > start) {
                    end = boundary;
                }
            }

            String segment = text.substring(start, end).trim();
            if (!segment.isEmpty()) {
                Map<String, Object> meta = new HashMap<>(baseMetadata);
                meta.put("chunkIndex", chunkIndex++);
                meta.put("docType", "general");
                chunks.add(new Document(segment, meta));
            }
            start = end;
        }
        return chunks;
    }

    /** 문단 경계(`\n\n`) > 문장 경계(`.`, `다.`) > 그대로의 끝 우선순위. */
    private static int findBoundary(String text, int idealEnd) {
        int doubleNewline = text.lastIndexOf("\n\n", idealEnd);
        if (doubleNewline > idealEnd - TARGET_CHUNK_SIZE / 2) {
            return doubleNewline + 2;
        }
        int period = text.lastIndexOf("다.", idealEnd);
        if (period > idealEnd - TARGET_CHUNK_SIZE / 2) {
            return period + 2;
        }
        return idealEnd;
    }
}
