package egovframework.springai.agent.mcp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Spring 컨테이너의 모든 빈에서 {@code @Tool} 메서드를 발견해 MCP 디스크립터로 등록한다.
 *
 * <p>이 클래스가 풀어주는 문제:
 * <ul>
 *   <li>11, 12장에서 만든 도구를 코드 변경 없이 MCP로 노출.</li>
 *   <li>도구 디스크립터 목록을 매 호출마다 만들지 않고 시작 시 1회 캐싱.</li>
 * </ul>
 *
 * <p>운영 환경에서 Spring AI 공식 MCP 스타터({@code spring-ai-starter-mcp-server-webmvc})를
 * 사용하면 이 클래스 같은 자체 등록기는 필요 없다. 이 장은 학습용으로 자체 등록기를
 * 두어 MCP 메시지 구조와 권한, 감사 흐름을 명확히 보여 준다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class McpToolRegistry implements SmartInitializingSingleton {

    private final Map<String, ToolBinding> bindings = new LinkedHashMap<>();
    private List<McpToolDescriptor> descriptors = List.of();

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    /**
     * 모든 싱글톤 빈이 만들어진 뒤에 도구를 스캔한다. {@code @PostConstruct}에서 모든 빈을
     * 강제로 꺼내면, 이 레지스트리를 주입받는 컨트롤러가 아직 생성 중이라 순환 참조가 난다.
     * {@link SmartInitializingSingleton}은 컨테이너 초기화가 끝난 뒤 1회 호출되므로 안전하다.
     */
    @Override
    public void afterSingletonsInstantiated() {
        // 모든 빈을 순회하며 @Tool 메서드를 찾는다. 맵의 키가 곧 빈 이름이므로 그대로 쓴다.
        for (Map.Entry<String, Object> entry : applicationContext.getBeansOfType(Object.class).entrySet()) {
            Object bean = entry.getValue();
            Class<?> clazz = applicationContext.getType(entry.getKey());
            if (clazz == null) clazz = bean.getClass();
            for (Method method : clazz.getDeclaredMethods()) {
                Tool toolAnno = method.getAnnotation(Tool.class);
                if (toolAnno == null) continue;
                String name = toolAnno.name().isEmpty() ? method.getName() : toolAnno.name();
                if (bindings.containsKey(name)) {
                    log.warn("MCP 도구 이름 충돌 — {}는 이미 등록되어 있어 무시합니다.", name);
                    continue;
                }
                bindings.put(name, new ToolBinding(bean, method));
            }
        }
        // 디스크립터 캐시 생성
        List<McpToolDescriptor> list = new ArrayList<>();
        for (Map.Entry<String, ToolBinding> e : bindings.entrySet()) {
            list.add(toDescriptor(e.getKey(), e.getValue().method));
        }
        this.descriptors = List.copyOf(list);
        log.info("MCP 도구 등록 완료 — {}개", descriptors.size());
    }

    public List<McpToolDescriptor> list() {
        return descriptors;
    }

    public ToolBinding find(String name) {
        return bindings.get(name);
    }

    private McpToolDescriptor toDescriptor(String name, Method method) {
        Tool tool = method.getAnnotation(Tool.class);
        List<McpToolDescriptor.Parameter> params = new ArrayList<>();
        for (Parameter p : method.getParameters()) {
            ToolParam paramAnno = p.getAnnotation(ToolParam.class);
            String description = paramAnno == null ? "" : paramAnno.description();
            boolean required = paramAnno == null || paramAnno.required();
            params.add(new McpToolDescriptor.Parameter(
                    p.getName(),
                    p.getType().getName(),
                    description,
                    required
            ));
        }
        return new McpToolDescriptor(name, tool.description(), params);
    }

    /** 도구 메서드 호출에 필요한 빈 + 메서드 묶음. */
    public record ToolBinding(Object bean, Method method) {
    }
}
