package egovframework.springai.document.governance;

import egovframework.springai.document.domain.DepartmentCandidate;
import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.DocumentCategory;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyType;
import egovframework.springai.document.service.EgovDocumentAnalysisService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 캐시 재사용과 개인정보 마스킹 검증. Redis와 LLM 대신 메모리 저장소와 Mock을 사용한다. */
class InstrumentedAnalysisServiceTest {

    private final EgovDocumentAnalysisService delegate = mock(EgovDocumentAnalysisService.class);
    private final AuditLogStore auditLogStore = mock(AuditLogStore.class);
    private final CostTracker costTracker = mock(CostTracker.class);
    private final MemoryCache cache = new MemoryCache();
    private final InstrumentedAnalysisService service =
            new InstrumentedAnalysisService(delegate, cache, auditLogStore, costTracker);

    @Test
    @DisplayName("같은 공문을 다시 분석하면 캐시 결과를 반환한다")
    void reusesCachedResult() {
        when(delegate.analyze(any())).thenReturn(analysis("실적 제출 요청"));

        DocumentAnalysis first = service.analyze(document("본문"));
        DocumentAnalysis second = service.analyze(document("본문"));

        assertThat(second).isEqualTo(first);
        verify(delegate, times(1)).analyze(any());
    }

    @Test
    @DisplayName("캐시 키와 감사 로그에는 개인정보를 남기지 않는다")
    void masksPersonalInformation() {
        when(delegate.analyze(any())).thenReturn(analysis("담당자 010-9876-5432에게 회신"));

        service.analyze(document("민원인 홍길동(900101-1234567), 연락처 010-1234-5678"));

        assertThat(cache.entries.keySet()).allSatisfy(key ->
                assertThat(key).doesNotContain("1234567").doesNotContain("1234-5678"));

        ArgumentCaptor<AuditLogEntry> saved = ArgumentCaptor.forClass(AuditLogEntry.class);
        verify(auditLogStore).save(saved.capture());
        assertThat(saved.getValue().maskedPrompt())
                .doesNotContain("1234567").doesNotContain("1234-5678").contains("홍길동");
        assertThat(saved.getValue().maskedResponse()).doesNotContain("9876-5432");
    }

    private static OfficialDocument document(String body) {
        return new OfficialDocument("행안부-2026-0421", "실적 제출", "행정안전부",
                LocalDate.of(2026, 5, 20), null, body, List.of());
    }

    private static DocumentAnalysis analysis(String summary) {
        return new DocumentAnalysis(DocumentCategory.values()[0], summary, List.of(),
                ReplyType.REPLY_REQUIRED, "2026-06-30",
                List.of(new DepartmentCandidate("정보화담당관실", "주관 부서", 0.9)), 0.9);
    }

    private static class MemoryCache implements SemanticCache {
        private final Map<String, String> entries = new HashMap<>();

        @Override
        public Optional<String> lookup(String namespace, String query) {
            return Optional.ofNullable(entries.get(query));
        }

        @Override
        public void store(String namespace, String query, String response) {
            entries.put(query, response);
        }
    }
}
