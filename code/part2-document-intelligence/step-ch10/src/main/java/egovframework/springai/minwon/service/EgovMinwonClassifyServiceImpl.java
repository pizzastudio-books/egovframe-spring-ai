package egovframework.springai.minwon.service;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.domain.Department;
import egovframework.springai.minwon.domain.MinwonCategory;
import egovframework.springai.minwon.domain.MinwonClassification;
import egovframework.springai.minwon.domain.Priority;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link EgovMinwonClassifyService}의 4장 구현체.
 *
 * <p>본 클래스는 다음 흐름으로 동작한다.
 *
 * <ol>
 *   <li>입력 검증</li>
 *   <li>분류 enum 라벨 목록 + JSON 스키마를 시스템 메시지에 주입</li>
 *   <li>{@code classifierChatClient}를 호출해 JSON 응답 수신</li>
 *   <li>{@link BeanOutputConverter}로 JSON → {@link MinwonClassification} 변환</li>
 *   <li>{@link Validator}로 필드 검증. 실패 시 최대 {@code MAX_RETRIES}회 재시도</li>
 * </ol>
 *
 * <p>3장 대비 핵심 변화: {@code .call().content()} 가 아니라 {@code .call().entity()}를
 * 사용하지 않고, 명시적으로 {@link BeanOutputConverter}를 만들고 응답 문자열을 변환한다.
 * 이렇게 한 이유는 두 가지다.
 * <ol>
 *   <li>{@code getFormat()}을 시스템 메시지에 우리가 직접 주입할 수 있다.
 *       사용자 메시지에만 format이 들어가는 {@code .entity()} 방식보다 통제가 명확.</li>
 *   <li>변환 실패 시 raw 응답을 로그에 남길 수 있다 — 운영 디버깅에 결정적이다.</li>
 * </ol>
 *
 * <p>본 챕터는 단순 재시도(직접 호출)를 사용한다. Spring Retry를 도입하지 않은
 * 이유는 의존성을 가볍게 두기 위함이다. 5장에서 Advisor 체인으로 옮긴다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service("egovMinwonClassifyService")
public class EgovMinwonClassifyServiceImpl implements EgovMinwonClassifyService {

    /**
     * 분류 응답이 검증을 통과하지 못했을 때 재호출 횟수.
     * 3회 = "처음 호출 + 재시도 2회". 4회 이상은 비용·지연 대비 효과 미미.
     */
    private static final int MAX_RETRIES = 2;

    private final ChatClient classifierChatClient;
    private final MinwonPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;
    private final Validator validator;
    private final BeanOutputConverter<MinwonClassification> converter;

    public EgovMinwonClassifyServiceImpl(@Qualifier("classifierChatClient") ChatClient classifierChatClient,
                                         MinwonPromptTemplates promptTemplates,
                                         EgovMinwonProperties properties,
                                         Validator validator) {
        this.classifierChatClient = classifierChatClient;
        this.promptTemplates = promptTemplates;
        this.properties = properties;
        this.validator = validator;

        // BeanOutputConverter는 thread-safe하므로 한 번 만들어 재사용한다.
        // getFormat()이 반환하는 JSON 스키마 지시문이 시스템 메시지에 주입된다.
        this.converter = new BeanOutputConverter<>(MinwonClassification.class);
    }

    @Override
    public MinwonClassification classify(String body) {
        if (!StringUtils.hasText(body)) {
            throw new IllegalArgumentException("민원 본문이 비어 있습니다.");
        }

        String systemMessage = buildSystemMessage();
        String userMessage = "민원 본문:\n" + body;

        ClassificationFailedException lastFailure = null;

        for (int attempt = 1; attempt <= MAX_RETRIES + 1; attempt++) {
            String rawResponse = null;
            try {
                log.debug("분류 호출 시도 {}/{} — body.len={}",
                          attempt, MAX_RETRIES + 1, body.length());

                rawResponse = classifierChatClient.prompt()
                        .system(systemMessage)
                        .user(userMessage)
                        .call()
                        .content();

                // 1) JSON → 객체 변환
                MinwonClassification result = converter.convert(rawResponse);

                if (result == null) {
                    throw new ClassificationFailedException(
                            "BeanOutputConverter가 null을 반환했습니다.");
                }

                // 2) Bean Validation 검증
                Set<ConstraintViolation<MinwonClassification>> violations =
                        validator.validate(result);
                if (!violations.isEmpty()) {
                    String details = violations.stream()
                            .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                            .collect(Collectors.joining("; "));
                    throw new ClassificationFailedException("응답 검증 실패 — " + details);
                }

                log.debug("분류 성공 — category={}, priority={}, attempt={}",
                          result.getCategory(), result.getPriority(), attempt);
                return result;
            } catch (Exception e) {
                // raw 응답을 항상 로그에 남긴다. 운영 디버깅의 결정적 단서.
                log.warn("분류 시도 {}/{} 실패 — raw='{}', error={}",
                         attempt,
                         MAX_RETRIES + 1,
                         truncate(rawResponse, 300),
                         e.getMessage());
                lastFailure = (e instanceof ClassificationFailedException ce)
                        ? ce
                        : new ClassificationFailedException(
                              "분류 응답 변환 실패", e);
            }
        }

        throw lastFailure != null
                ? lastFailure
                : new ClassificationFailedException("알 수 없는 사유로 분류에 실패했습니다.");
    }

    /**
     * 분류 enum 라벨 목록과 BeanOutputConverter의 JSON 스키마를 합쳐 시스템 메시지를 만든다.
     */
    private String buildSystemMessage() {
        String categories = Arrays.stream(MinwonCategory.values())
                .map(MinwonCategory::label)
                .collect(Collectors.joining(", "));
        String priorities = Arrays.stream(Priority.values())
                .map(Priority::label)
                .collect(Collectors.joining(", "));
        String departments = Arrays.stream(Department.values())
                .map(Department::label)
                .collect(Collectors.joining(", "));

        return promptTemplates.renderClassifySystem(
                properties.getOrgName(),
                LocalDate.now().toString(),
                categories,
                priorities,
                departments,
                converter.getFormat()
        );
    }

    private static String truncate(String s, int max) {
        if (s == null) return "(null)";
        return s.length() <= max ? s : s.substring(0, max) + "...(truncated)";
    }
}
