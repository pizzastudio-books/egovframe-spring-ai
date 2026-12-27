package egovframework.springai.agent.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;

/**
 * 요청 헤더에서 사용자 정보를 꺼내 {@link EgovUserContextHolder}에 적재하는 필터.
 *
 * <p>지원 헤더:
 * <ul>
 *   <li>{@code X-User-Id}: 사용자 식별자(미존재 시 "anonymous")</li>
 *   <li>{@code X-User-Permissions}: 콤마로 구분된 {@link ToolPermission} 이름 목록</li>
 * </ul>
 *
 * <p>실제 운영에서는 eGovFrame 로그인 인증 후 세션에서 사용자/권한을 꺼내는
 * 별도 필터로 교체된다. 이 장은 학습 데모용 단순 인증.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
@RequiredArgsConstructor
public class UserContextFilter extends OncePerRequestFilter {

    private final EgovUserContextHolder userContext;

    @Value("${egov.mcp.auth.enabled:true}")
    private boolean mcpAuthEnabled;

    /** MCP 요청의 권한은 McpAuthFilter가 토큰을 기준으로 지정한다. 토큰 인증을 끄면 헤더 권한을 적용한다. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return mcpAuthEnabled && request.getServletPath().startsWith("/mcp/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String userId = request.getHeader("X-User-Id");
        String permsHeader = request.getHeader("X-User-Permissions");

        Set<ToolPermission> permissions = EnumSet.noneOf(ToolPermission.class);
        if (permsHeader != null && !permsHeader.isBlank()) {
            Arrays.stream(permsHeader.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .forEach(name -> {
                        try {
                            permissions.add(ToolPermission.valueOf(name));
                        } catch (IllegalArgumentException ignored) {
                            // 잘못된 권한 이름은 조용히 무시. 보안 측면에서 알 수 없는
                            // 권한을 받아들이지 않는 게 안전.
                        }
                    });
        }
        userContext.bind(userId, permissions);

        try {
            chain.doFilter(request, response);
        } finally {
            userContext.clear();
        }
    }
}
