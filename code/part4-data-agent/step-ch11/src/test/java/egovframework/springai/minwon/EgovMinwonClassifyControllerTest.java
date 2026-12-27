package egovframework.springai.minwon;

import egovframework.springai.minwon.controller.EgovMinwonClassifyController;
import egovframework.springai.minwon.domain.MinwonClassification;
import egovframework.springai.minwon.service.EgovMinwonClassifyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 분류 API 응답 검증. LLM은 호출하지 않는다. */
@WebMvcTest(EgovMinwonClassifyController.class)
@ContextConfiguration(classes = EgovMinwonClassifyController.class)
class EgovMinwonClassifyControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EgovMinwonClassifyService classifyService;

    @Test
    @DisplayName("회신 초안이 없는 분류 결과도 200으로 반환한다")
    void returnsOkWhenDraftReplyIsMissing() throws Exception {
        MinwonClassification result = new MinwonClassification();
        result.setSummary("가로등 고장 신고");
        result.setCategory("도로교통");
        result.setPriority("보통");
        result.setDepartmentCandidates(List.of("도로과"));
        when(classifyService.classify(anyString())).thenReturn(result);

        mvc.perform(post("/api/v1/minwon/classify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"집 앞 가로등이 꺼졌습니다.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draftReply").value(""));
    }
}
