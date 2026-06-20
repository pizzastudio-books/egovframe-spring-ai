package com.example.springai2demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring AI 2.0 + Spring Boot 4.0 데모 진입점.
 *
 * <p>본 모듈은 본 서적 1~13장의 베이스라인(eGovFrame 5.0 + Spring Boot 3.5.6)과
 * 완전히 분리된 별도 프로젝트다. eGovFrame 차세대(Spring Boot 4.0 기반)가 출시될 때
 * 자연스럽게 이전 가능한 코딩 패턴을 미리 확인하는 학습용.
 *
 * <p>1.x → 2.0의 주요 차이:
 * <ul>
 *   <li>Spring Boot 3.x → 4.0 (Jackson 3 표준, Java 21 최소)</li>
 *   <li>ChatOptions 빌더 강제 — 1.x의 단축형 일부 제거</li>
 *   <li>PromptChatMemoryAdvisor 제거 — MessageChatMemoryAdvisor 단일화</li>
 *   <li>MCP 패키지 이동: org.springaicommunity.mcp → org.springframework.ai.mcp.annotation</li>
 *   <li>Streamable HTTP가 새 MCP 기본 전송 방식</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 2.0
 */
@SpringBootApplication
public class SpringAi2DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringAi2DemoApplication.class, args);
    }
}
