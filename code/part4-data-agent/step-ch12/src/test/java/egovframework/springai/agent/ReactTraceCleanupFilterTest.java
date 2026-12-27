package egovframework.springai.agent;

import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactTraceCleanupFilter;
import egovframework.springai.document.governance.CorrelationIdFilter;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** 요청 종료 후 트레이스 삭제 검증. */
class ReactTraceCleanupFilterTest {

    private final ReactDecisionLog decisionLog = new ReactDecisionLog();
    private final Filter cleanup = new ReactTraceCleanupFilter(decisionLog);
    private int stepsDuringRequest;

    @Test
    @DisplayName("트레이스를 반환하지 않는 요청의 기록도 삭제한다")
    void clearsTrace() throws Exception {
        String correlationId = call(new CorrelationIdFilter(), cleanup);
        assertThat(stepsDuringRequest).isEqualTo(1);
        assertThat(decisionLog.currentStepCount(correlationId)).isZero();
    }

    @Test
    @DisplayName("필터 순서가 바뀌어도 기록을 삭제한다")
    void clearsTraceRegardlessOfOrder() throws Exception {
        String correlationId = call(cleanup, new CorrelationIdFilter());
        assertThat(stepsDuringRequest).isEqualTo(1);
        assertThat(decisionLog.currentStepCount(correlationId)).isZero();
    }

    @Test
    @DisplayName("같은 ID를 사용한 다른 요청이 끝나도 진행 중인 트레이스는 유지한다")
    void keepsTraceOfRunningRequest() throws Exception {
        decisionLog.start("shared-id");
        decisionLog.append("shared-id", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 1L);

        MockHttpServletRequest other = request("/api/v1/minwon");
        other.addHeader(CorrelationIdFilter.HEADER, "shared-id");
        new MockFilterChain(new HttpServlet() {
            @Override
            protected void service(HttpServletRequest req, HttpServletResponse res) {
                // 트레이스와 관계없는 API
            }
        }, new CorrelationIdFilter(), cleanup).doFilter(other, new MockHttpServletResponse());

        assertThat(decisionLog.currentStepCount("shared-id")).isEqualTo(1);
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        return request;
    }

    private String call(Filter... filters) throws Exception {
        HttpServlet endpoint = new HttpServlet() {
            @Override
            protected void service(HttpServletRequest req, HttpServletResponse res) {
                String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
                decisionLog.append(correlationId, "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 1L);
                stepsDuringRequest = decisionLog.currentStepCount(correlationId);
            }
        };
        MockHttpServletResponse response = new MockHttpServletResponse();
        new MockFilterChain(endpoint, filters)
                .doFilter(request("/api/v3/agent/ask"), response);
        return response.getHeader(CorrelationIdFilter.HEADER);
    }
}
