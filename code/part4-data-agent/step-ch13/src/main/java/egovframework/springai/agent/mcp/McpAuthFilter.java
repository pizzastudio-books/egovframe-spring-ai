package egovframework.springai.agent.mcp;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * MCP 엔드포인트({@code /mcp/**}) 전용 토큰 인증 필터.
 *
 * <p>MCP는 외부 시스템이 호출하므로 헤더 기반 단순 인증(11장)으로는 부족하다.
 * 이 장은 다음 단순 보안 모델을 적용한다.
 *
 * <ul>
 *   <li>{@code Authorization: Bearer <token>} 헤더 필수</li>
 *   <li>토큰별 사전 매핑된 권한 세트 부여</li>
 * </ul>
 *
 * <p>운영 도입 시:
 * <ul>
 *   <li>토큰 발급/회수는 별도 관리 콘솔에서 처리</li>
 *   <li>토큰 저장은 Redis 또는 KMS</li>
 *   <li>이 장의 정적 매핑은 학습용</li>
 *   <li>OAuth 2.0 또는 mTLS로 교체하는 단계가 자연스러운 다음 점프</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class McpAuthFilter extends OncePerRequestFilter {

    private final EgovUserContextHolder userContext;

    /**
     * 학습용 정적 토큰 매핑.
     * application.yml의 {@code egov.mcp.tokens.<token>}으로 분리하는 패턴 권장.
     */
    private static final Map<String, Set<ToolPermission>> TOKEN_TO_PERMISSIONS = Map.of(
            "TOKEN_PLANNING", EnumSet.of(ToolPermission.PUBLIC_DATA_READ,
                                          ToolPermission.BUDGET_READ,
                                          ToolPermission.POLICY_ANALYTICS_READ),
            "TOKEN_HR",       EnumSet.of(ToolPermission.HR_READ,
                                          ToolPermission.ATTENDANCE_READ),
            "TOKEN_PUBLIC",   EnumSet.of(ToolPermission.PUBLIC_DATA_READ)
    );

    @Value("${egov.mcp.auth.enabled:true}")
    private boolean authEnabled;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 헬스 엔드포인트는 인증 면제.
        String path = request.getServletPath();
        return !path.startsWith("/mcp/") || path.equals("/mcp/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!authEnabled) {
            // 로컬 개발 편의를 위한 비활성화 옵션. 운영에선 절대 false 금지.
            chain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("MCP 인증 헤더 누락 — uri={}", request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"status\":\"UNAUTHORIZED\",\"message\":\"Authorization Bearer 토큰이 필요합니다.\"}");
            return;
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        Set<ToolPermission> permissions = TOKEN_TO_PERMISSIONS.get(token);
        if (permissions == null) {
            log.warn("MCP 알 수 없는 토큰 — token={}, uri={}",
                     maskedToken(token), request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"status\":\"UNAUTHORIZED\",\"message\":\"등록되지 않은 토큰입니다.\"}");
            return;
        }

        // 토큰에서 사용자 ID 추출: 이 장은 토큰 자체를 사용자 식별자로 사용.
        userContext.bind("mcp:" + token, permissions);
        try {
            chain.doFilter(request, response);
        } finally {
            userContext.clear();
        }
    }

    private static String maskedToken(String token) {
        if (token == null || token.length() < 4) return "(short)";
        return token.substring(0, 4) + "...(masked)";
    }

    /** 학습용 토큰 매핑 노출: 운영에선 제거. */
    public static Map<String, Set<ToolPermission>> staticTokenMap() {
        return Map.copyOf(TOKEN_TO_PERMISSIONS);
    }
}
