package egovframework.springai.document.governance;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 모든 HTTP 요청에 correlationId를 부여하고 MDC에 적재하는 필터.
 *
 * <p>correlationId는 다음 위치에서 흐른다.
 * <ol>
 *   <li>요청 헤더 {@code X-Correlation-Id}가 있으면 그 값을 그대로 사용 (운영 환경의 게이트웨이가 부여한 ID).</li>
 *   <li>없으면 UUID 새로 생성.</li>
 *   <li>{@code MDC}에 {@code correlationId} 키로 적재.</li>
 *   <li>응답 헤더 {@code X-Correlation-Id}로 클라이언트에 회송.</li>
 *   <li>요청 처리 종료 시 MDC 정리(누수 방지).</li>
 * </ol>
 *
 * <p>MDC에 적재되면 로그 출력 패턴에서 자동으로 correlationId가 모든 로그 라인에
 * 포함된다. logback 패턴 예: {@code %X{correlationId}}.
 *
 * <p>{@link Ordered#HIGHEST_PRECEDENCE}로 설정하지 않는 이유는 Spring Security 등
 * 다른 필터가 먼저 동작해도 본 필터가 MDC를 채우면 그 시점부터의 로그에 ID가 붙기
 * 때문이다. 표준 우선순위로 두는 편이 디버그 친화적이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            // MDC는 스레드 단위 저장소다. 요청 종료 시 반드시 정리.
            MDC.remove(MDC_KEY);
        }
    }
}
