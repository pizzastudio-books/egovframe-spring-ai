package egovframework.springai.agent.react;

import egovframework.springai.document.governance.CorrelationIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * 트레이스를 반환하지 않는 요청이 끝나면 메모리에 남은 기록을 삭제한다.
 *
 * <p>{@code /ask-react}는 서비스에서 트레이스를 회수해 응답에 넣는다. {@code /ask}와 {@code /mcp/tools/call} 요청의
 * 기록은 이 필터에서 삭제한다. 다른 API에는 적용하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ReactTraceCleanupFilter extends OncePerRequestFilter {

    private static final Set<String> PATHS = Set.of("/api/v3/agent/ask", "/mcp/tools/call");

    private final ReactDecisionLog decisionLog;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !PATHS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            // CorrelationIdFilter가 응답 헤더에 넣은 값을 사용하므로 두 필터의 순서와 무관하다.
            String correlationId = response.getHeader(CorrelationIdFilter.HEADER);
            if (correlationId != null) {
                decisionLog.finishAndDrain(correlationId);
            }
        }
    }
}
