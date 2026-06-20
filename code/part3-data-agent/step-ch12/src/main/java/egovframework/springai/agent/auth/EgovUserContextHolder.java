package egovframework.springai.agent.auth;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 현재 요청의 사용자 컨텍스트 조회기.
 *
 * <p>실제 운영에서는 다음 어댑터로 교체한다.
 * <ul>
 *   <li>eGovFrame {@code EgovUserDetails}에서 사용자 코드·권한 코드 추출</li>
 *   <li>Spring Security {@code SecurityContextHolder.getAuthentication()}</li>
 * </ul>
 *
 * <p>본 챕터는 학습용 단순 구현이다. 요청 헤더 {@code X-User-Id} + {@code X-User-Permissions}
 * (콤마 구분)를 받아 MDC와 ThreadLocal로 흘려보낸다.
 *
 * <p>Tool 호출 시점에 본 컴포넌트의 {@code currentUserId()}, {@code hasPermission()}을
 * 호출하면 컨텍스트가 자동으로 흐른다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
public class EgovUserContextHolder {

    private static final ThreadLocal<Set<ToolPermission>> PERMISSIONS_TL = new ThreadLocal<>();

    /**
     * 요청 처리 시작 시 사용자 정보를 ThreadLocal에 적재한다.
     * 본 챕터는 {@link egovframework.springai.agent.auth.UserContextFilter}가 호출한다.
     */
    public void bind(String userId, Set<ToolPermission> permissions) {
        if (userId != null) MDC.put("userId", userId);
        PERMISSIONS_TL.set(permissions == null ? Collections.emptySet() : new HashSet<>(permissions));
    }

    public void clear() {
        MDC.remove("userId");
        PERMISSIONS_TL.remove();
    }

    /** 현재 요청 사용자 ID. MDC에서 꺼낸다. */
    public String currentUserId() {
        String id = MDC.get("userId");
        return id == null ? "anonymous" : id;
    }

    /** 현재 사용자가 특정 권한을 보유하는지. */
    public boolean hasPermission(ToolPermission permission) {
        Set<ToolPermission> perms = PERMISSIONS_TL.get();
        return perms != null && perms.contains(permission);
    }

    /**
     * 권한 필요. 없으면 {@link ToolAccessDeniedException}.
     *
     * <p>모든 도구 메서드의 첫 줄에서 호출한다.
     */
    public void requirePermission(String toolName, ToolPermission permission) {
        if (!hasPermission(permission)) {
            throw new ToolAccessDeniedException(toolName, permission, currentUserId());
        }
    }
}
