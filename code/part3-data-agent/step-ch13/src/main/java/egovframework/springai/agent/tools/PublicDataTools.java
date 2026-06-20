package egovframework.springai.agent.tools;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.domain.PublicDataItem;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 공공데이터포털({@code data.go.kr}) 연동 도구.
 *
 * <p>실제 운영에서는 공공데이터포털 API 키를 받아 HTTP 호출을 한다. 본 챕터는
 * <strong>학습용 Mock 데이터셋</strong>을 반환한다. 운영 도입 시 본 클래스의 메서드
 * 본문만 RestClient 기반 호출로 교체하면 된다 — @Tool 메서드 시그니처와
 * 매개변수 설명은 그대로 유지.
 *
 * <p>{@code @Tool} 어노테이션의 description은 LLM이 "이 도구를 언제 써야 하는지"를
 * 판단하는 첫 단서다. 따라서 description은 한국어로 풀어 쓰는 편이 한국어 모델에서
 * 안정적이다. 매개변수도 {@code @ToolParam}으로 각각 설명을 단다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
@RequiredArgsConstructor
public class PublicDataTools {

    private final EgovUserContextHolder userContext;
    private final ToolInvocationAuditor auditor;

    /** 학습용 Mock 데이터셋. */
    private static final Map<String, List<PublicDataItem>> MOCK_INDICATOR = Map.of(
            "주민등록인구", List.of(
                    new PublicDataItem("서울특별시", "주민등록인구", 9_421_345, "명", "2026-04"),
                    new PublicDataItem("부산광역시", "주민등록인구", 3_287_410, "명", "2026-04"),
                    new PublicDataItem("○○시",      "주민등록인구", 412_870, "명", "2026-04")
            ),
            "출생아수", List.of(
                    new PublicDataItem("서울특별시", "출생아수", 38_124, "명", "2025"),
                    new PublicDataItem("부산광역시", "출생아수", 12_988, "명", "2025"),
                    new PublicDataItem("○○시",      "출생아수", 2_341,  "명", "2025")
            )
    );

    /**
     * 행정구역별 공공 통계 지표를 조회한다.
     *
     * <p>LLM이 본 도구를 부르는 전형적 시나리오:
     * <ul>
     *   <li>"우리 시 주민등록인구가 얼마야?" → indicator="주민등록인구", region="○○시"</li>
     *   <li>"작년 출생아 수 알려줘" → indicator="출생아수", region 미지정</li>
     * </ul>
     */
    @Tool(description = """
            공공데이터포털(data.go.kr)에서 행정구역별 공공 통계 지표를 조회한다.
            인구·출생아 수 등 시도/시군구 단위 지표를 가져올 때 사용한다.
            """)
    public List<PublicDataItem> searchPublicIndicator(
            @ToolParam(description = "지표명. 예: '주민등록인구', '출생아수'") String indicator,
            @ToolParam(description = "행정구역 이름(선택). 미지정이면 전체 반환", required = false) String region
    ) {
        return auditor.audit("searchPublicIndicator", ToolPermission.PUBLIC_DATA_READ.name(),
                "indicator=" + indicator + ",region=" + region, () -> {
            userContext.requirePermission("searchPublicIndicator", ToolPermission.PUBLIC_DATA_READ);

            List<PublicDataItem> items = MOCK_INDICATOR.getOrDefault(indicator, List.of());
            if (region == null || region.isBlank()) return items;
            return items.stream()
                    .filter(i -> i.region().contains(region.trim()))
                    .toList();
        });
    }
}
