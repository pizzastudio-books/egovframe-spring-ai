package egovframework.springai.document.governance;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.service.DocumentAnalysisException;
import egovframework.springai.document.service.EgovDocumentAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 정답셋 기반 단순 평가 서비스.
 *
 * <p>본 서비스가 답하는 운영 질문:
 * <ol>
 *   <li>지난주 운영팀이 검증한 100건의 공문을 다시 분석하면 카테고리/회신유형이 일치하는가?</li>
 *   <li>프롬프트 또는 모델을 바꿨을 때 정확도가 올라갔는가, 떨어졌는가?</li>
 *   <li>어느 카테고리에서 가장 많이 틀리는가?</li>
 * </ol>
 *
 * <p><strong>본격 LLM 평가 도구(RAGAS·deepeval)</strong>는 Python 생태계라 본 챕터는
 * 다음 두 단계로 구분한다.
 * <ul>
 *   <li><strong>본 챕터의 단순 평가</strong>: Java 안에서 카테고리·회신유형 일치율만 측정.</li>
 *   <li><strong>본격 평가</strong>: 감사 로그를 BigQuery 등으로 export → Python RAGAS 파이프라인.</li>
 * </ul>
 *
 * <p>본 챕터의 단순 평가만으로도 운영 도입 후 첫 한 달의 의사결정에는 충분하다 —
 * "분류 정확도가 매주 떨어지는가?"가 본 챕터의 가장 큰 답이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    /** 보고서에 포함될 오분류 최대 개수 — 너무 많으면 운영자가 한 화면에 못 본다. */
    private static final int MAX_MISMATCHES = 50;

    private final EgovDocumentAnalysisService analysisService;
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * 외부 JSON 파일에서 정답셋을 읽어 평가를 실행한다.
     *
     * <p>운영 워크플로:
     * <ol>
     *   <li>운영자가 매주 새 정답셋 JSON을 {@code src/main/resources/data/ground-truth/}에 추가.</li>
     *   <li>본 메서드를 호출하면 결과가 EvaluationReport로 반환.</li>
     *   <li>보고서를 감사 로그·대시보드에 영구 저장(별도 컴포넌트).</li>
     * </ol>
     */
    public EvaluationReport runFromResource(Resource resource) throws IOException {
        List<GroundTruthEntry> entries;
        try (InputStream is = resource.getInputStream()) {
            entries = mapper.readValue(is, new TypeReference<List<GroundTruthEntry>>() {});
        }
        return run(entries);
    }

    public EvaluationReport run(List<GroundTruthEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return new EvaluationReport(0, 0, 0, List.of(), LocalDateTime.now());
        }
        int categoryCorrect = 0;
        int replyTypeCorrect = 0;
        List<EvaluationReport.Mismatch> mismatches = new ArrayList<>();

        for (GroundTruthEntry e : entries) {
            try {
                DocumentAnalysis analysis = analysisService.analyze(e.document());

                boolean categoryOk = analysis.category() == e.expectedCategory();
                boolean replyOk = analysis.replyType() == e.expectedReplyType();

                if (categoryOk) categoryCorrect++;
                if (replyOk) replyTypeCorrect++;

                if ((!categoryOk || !replyOk) && mismatches.size() < MAX_MISMATCHES) {
                    mismatches.add(new EvaluationReport.Mismatch(
                            e.document().documentId(),
                            label(e.expectedCategory()),
                            label(analysis.category()),
                            label(e.expectedReplyType()),
                            label(analysis.replyType()),
                            e.notes()
                    ));
                }
            } catch (DocumentAnalysisException analysisError) {
                // 분석 자체 실패도 오분류와 같은 차원으로 기록 — 운영자가 패턴 분석할 자료.
                log.warn("평가 실행 중 분석 실패 — documentId={}", e.document().documentId());
                if (mismatches.size() < MAX_MISMATCHES) {
                    mismatches.add(new EvaluationReport.Mismatch(
                            e.document().documentId(),
                            label(e.expectedCategory()),
                            "(분석 실패)",
                            label(e.expectedReplyType()),
                            "(분석 실패)",
                            "DocumentAnalysisException: " + analysisError.getMessage()
                    ));
                }
            }
        }

        EvaluationReport report = new EvaluationReport(
                entries.size(),
                categoryCorrect,
                replyTypeCorrect,
                mismatches,
                LocalDateTime.now()
        );
        log.info("평가 완료 — total={}, categoryAcc={}, replyAcc={}",
                 report.totalCases(),
                 String.format("%.3f", report.categoryAccuracy()),
                 String.format("%.3f", report.replyTypeAccuracy()));
        return report;
    }

    private static String label(Enum<?> e) {
        return e == null ? "(null)" : e.name();
    }
}
