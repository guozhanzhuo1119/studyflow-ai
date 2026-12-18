package com.studyflow.service;

import com.studyflow.ai.AiDtos;
import com.studyflow.ai.StudyAgent;
import com.studyflow.dto.ArchiveDtos;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.KnowledgePoint;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.KnowledgePointMapper;
import com.studyflow.mapper.SubjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 归档 Agent 编排逻辑单元测试（D4 · 金路径）。
 *
 * 用 mock 隔离 StudyAgent（AI）与三个 Mapper（数据库），只验证 ArchiveService 的编排：
 * 真实结构 -> 调 Agent -> 草稿映射到 view。全程不连 DeepSeek、不连 MySQL。
 */
class ArchiveServiceTest {

    private static final String KP_ID = "kp-math-001";
    private static final String KP_NAME = "函数单调性";

    private StudyAgent studyAgent;
    private DisciplineMapper disciplineMapper;
    private SubjectMapper subjectMapper;
    private KnowledgePointMapper knowledgePointMapper;
    private ArchiveService service;

    @BeforeEach
    void setUp() {
        studyAgent = mock(StudyAgent.class);
        disciplineMapper = mock(DisciplineMapper.class);
        subjectMapper = mock(SubjectMapper.class);
        knowledgePointMapper = mock(KnowledgePointMapper.class);

        // 造一份"库里真实存在的结构"
        Discipline disc = new Discipline();
        disc.setId("disc-math");
        disc.setName("数学");
        disc.setOrderNum(1);

        Subject subject = new Subject();
        subject.setId("subj-math1");
        subject.setDisciplineId("disc-math");
        subject.setName("高等数学");

        KnowledgePoint kp = new KnowledgePoint();
        kp.setId(KP_ID);
        kp.setName(KP_NAME);
        kp.setSectionId("sec-1");

        when(disciplineMapper.selectList(any())).thenReturn(List.of(disc));
        when(subjectMapper.selectList(isNull())).thenReturn(List.of(subject));
        when(knowledgePointMapper.selectList(isNull())).thenReturn(List.of(kp));

        service = new ArchiveService(studyAgent, disciplineMapper, subjectMapper, knowledgePointMapper);
    }

    @Test
    void goldPath_createProblemWithRealKnowledgePoint_staysAsPreview() {
        // 用户原文：既是要录入的题，也包含题干 => 来源校验应通过
        String userMessage = "录入这道题：判断函数 f(x)=x^2 在 x>0 上是否单调递增。答：是。";
        String questionContent = "判断函数 f(x)=x^2 在 x>0 上是否单调递增。答：是。";

        // AI 返回一条合法 create_problem 草稿，知识点 id 是真实存在的
        AiDtos.StudyAction action = new AiDtos.StudyAction(
                "create_problem", "explicit", 0.9,
                null, null, null, null,                 // 归档类字段不用
                "单调性判断题", questionContent, null, null,
                "judge", "[]", "正确", "x^2 在 x>0 导数为正", "3",
                KP_ID, KP_NAME, questionContent.substring(0, 10));

        when(studyAgent.chat(anyString(), eq(userMessage)))
                .thenReturn(new AiDtos.StudyReply("已识别为一道题，请确认录入。", List.of(action)));

        ArchiveDtos.ArchiveChatResponse response = service.chat(
                new ArchiveDtos.ArchiveChatRequest(userMessage, "strict", List.of()));

        // 断言：Agent 回复透传
        assertThat(response.reply()).isEqualTo("已识别为一道题，请确认录入。");
        // 断言：产出一条预览草稿
        assertThat(response.actions()).hasSize(1);
        ArchiveDtos.ArchiveActionView view = response.actions().get(0);
        assertThat(view.type()).isEqualTo("create_problem");
        assertThat(view.title()).isEqualTo("单调性判断题");
        assertThat(view.content()).isEqualTo(questionContent);
        assertThat(view.questionType()).isEqualTo("judge");
        assertThat(view.answer()).isEqualTo("正确");
        assertThat(view.difficulty()).isEqualTo(3);
        // 断言：真实知识点 id 被保留，名称用库里的真实名称
        assertThat(view.ownerId()).isEqualTo(KP_ID);
        assertThat(view.targetName()).isEqualTo(KP_NAME);
        // 断言：题干来自用户原文 => 来源校验 ok；只是草稿，未真正写库（needCreate=false）
        assertThat(view.sourceOk()).isEqualTo("ok");
        assertThat(view.needCreate()).isFalse();

        // 断言：确实调用了是一次 Agent（没真调模型，是 mock）
        verify(studyAgent).chat(anyString(), eq(userMessage));
    }
}
