package egovframework.springai.document.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 9장 배치 비동기 실행 환경 설정.
 *
 * <p>{@code documentBatchExecutor} 빈을 정의한다. 단일 배치 작업당 1개의 스레드를
 * 점유하고, 동시 배치는 최대 2개까지 허용한다. 큐 크기는 8 — 큐가 가득 차면 호출자가
 * RejectedExecutionException을 받는다.
 *
 * <p>이 한도 결정의 이유:
 * <ul>
 *   <li>LLM 호출이 외부 API라 동시 처리량 증가가 비용·레이트 리밋에 직접 영향.</li>
 *   <li>한 배치 안에서는 순차 처리하므로 스레드 풀의 동시성은 "동시 배치 작업 수"가 된다.</li>
 *   <li>운영 콘솔에서 두 배치 이상이 동시 진행되면 모니터링 복잡도가 급증.</li>
 * </ul>
 *
 * <p>{@link EnableAsync}는 본 챕터 범위에서 직접 사용하진 않지만, 후속 챕터(10장)에서
 * {@code @Async} 어노테이션 기반 호출을 추가할 때 같은 ThreadPoolTaskExecutor에
 * 묶어 두기 위해 미리 활성화한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
@EnableAsync
public class BatchExecutionConfig {

    @Bean(name = "documentBatchExecutor")
    public AsyncTaskExecutor documentBatchExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(8);
        executor.setThreadNamePrefix("doc-batch-");
        // 우아한 종료: 배치 진행 중 SIGTERM 들어오면 30초까지는 기다린다.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
