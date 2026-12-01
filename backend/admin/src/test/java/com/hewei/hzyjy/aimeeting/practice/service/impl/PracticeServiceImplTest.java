package com.hewei.hzyjy.aimeeting.practice.service.impl;

import com.alibaba.fastjson2.JSON;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.PracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticePassRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeSessionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeUnknownRespDTO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.PracticeProgressDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionBankDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionDO;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.PracticeProgressMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankQuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.UserQuestionMasteryMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 刷题核心规则的单测：题库合并顺序、答案下发时机、不会的幂等、过的推进与收尾。
 *
 * <p>这些规则都在数据库唯一键与条件更新的配合下生效，但业务分支（尤其“不重复计数”）可以脱离数据库先行验证。</p>
 */
@ExtendWith(MockitoExtension.class)
class PracticeServiceImplTest {

    private static final Long USER_ID = 7L;

    @Mock
    private QuestionBankMapper questionBankMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private QuestionBankQuestionMapper questionBankQuestionMapper;
    @Mock
    private UserQuestionMasteryMapper masteryMapper;
    @Mock
    private PracticeProgressMapper progressMapper;

    @InjectMocks
    private PracticeServiceImpl practiceService;

    @Test
    void startRoundShouldMergeBySelectedBankOrderAndDropDuplicates() {
        when(questionBankMapper.selectList(any())).thenReturn(List.of(bank(1L), bank(2L)));
        when(questionBankQuestionMapper.listQuestionIds(1L)).thenReturn(List.of(11L, 12L));
        when(questionBankQuestionMapper.listQuestionIds(2L)).thenReturn(List.of(12L, 13L));
        stubInsertProgress(99L);
        stubQuestion(11L);
        when(masteryMapper.listByUserAndQuestions(eq(USER_ID), any())).thenReturn(List.of());

        PracticeStartReqDTO request = new PracticeStartReqDTO();
        request.setBankIds(List.of(1L, 2L));
        PracticeSessionRespDTO session = practiceService.startRound(USER_ID, request);

        ArgumentCaptor<PracticeProgressDO> captor = ArgumentCaptor.forClass(PracticeProgressDO.class);
        verify(progressMapper).insert(captor.capture());
        assertEquals(List.of(11L, 12L, 13L), JSON.parseArray(captor.getValue().getQuestionIds(), Long.class));
        assertEquals(3, session.getTotal());
        assertEquals(11L, session.getQuestion().getQuestionId());
        assertFalse(session.getQuestion().getRevealAnswer());
        assertNull(session.getQuestion().getAnswer());
    }

    @Test
    void markUnknownShouldReturnAnswerAndCountOnlyOncePerRound() {
        PracticeProgressDO progress = progress(99L, 0, "[11,12]", "[]");
        when(progressMapper.selectOne(any())).thenReturn(progress);
        stubQuestion(11L);
        when(questionMapper.selectById(11L)).thenReturn(question(11L));
        when(progressMapper.compareAndSetUnknown(eq(99L), eq(USER_ID), eq("[]"), anyString())).thenReturn(1);
        when(masteryMapper.findUnknownCount(USER_ID, 11L)).thenReturn(1);

        PracticeUnknownRespDTO first = practiceService.markUnknown(USER_ID, 99L);
        assertEquals(1, first.getUnknownCount());
        assertEquals(1, first.getRoundUnknownCount());
        assertFalse(first.getAlreadyMarked());
        assertEquals("答案 11", first.getAnswer());
        verify(masteryMapper).increaseUnknownCount(USER_ID, 11L);

        // 同一轮第二次点「不会」：本轮集合里已经包含该题，不再累加。
        PracticeProgressDO marked = progress(99L, 0, "[11,12]", "[11]");
        when(progressMapper.selectOne(any())).thenReturn(marked);
        when(masteryMapper.findUnknownCount(USER_ID, 11L)).thenReturn(1);
        PracticeUnknownRespDTO second = practiceService.markUnknown(USER_ID, 99L);

        assertTrue(second.getAlreadyMarked());
        verify(masteryMapper).increaseUnknownCount(USER_ID, 11L);
    }

    @Test
    void markPassShouldAdvanceToNextQuestion() {
        PracticeProgressDO progress = progress(99L, 0, "[11,12]", "[]");
        when(progressMapper.selectOne(any())).thenReturn(progress);
        when(progressMapper.advance(eq(99L), eq(USER_ID), eq(0), eq(1), anyString())).thenReturn(1);
        when(questionMapper.selectById(12L)).thenReturn(question(12L));
        when(masteryMapper.listByUserAndQuestions(eq(USER_ID), any())).thenReturn(List.of());

        PracticePassRespDTO result = practiceService.markPass(USER_ID, 99L);

        assertFalse(result.getFinished());
        assertEquals(11L, result.getPassedQuestionId());
        assertEquals(12L, result.getSession().getQuestion().getQuestionId());
        assertEquals(1, result.getSession().getCurrentIndex());
        verify(masteryMapper).markMastered(USER_ID, 11L);
    }

    @Test
    void markPassOnLastQuestionShouldFinishAndClearProgress() {
        PracticeProgressDO progress = progress(99L, 1, "[11,12]", "[11]");
        when(progressMapper.selectOne(any())).thenReturn(progress);
        when(progressMapper.advance(eq(99L), eq(USER_ID), eq(1), eq(2), anyString())).thenReturn(1);

        PracticePassRespDTO result = practiceService.markPass(USER_ID, 99L);

        assertTrue(result.getFinished());
        assertNull(result.getSession());
        verify(progressMapper).deleteById(99L);
        verify(masteryMapper).markMastered(USER_ID, 12L);
    }

    @Test
    void viewQuestionShouldRevealAnswerOnlyForAnsweredQuestion() {
        PracticeProgressDO progress = progress(99L, 2, "[11,12,13]", "[11]");
        when(progressMapper.selectOne(any())).thenReturn(progress);
        when(questionMapper.selectById(11L)).thenReturn(question(11L));
        when(masteryMapper.listByUserAndQuestions(eq(USER_ID), any())).thenReturn(List.of());

        // 回看已经过掉的第一题：答案可见，但 question.current = false
        PracticeSessionRespDTO past = practiceService.viewQuestion(USER_ID, 99L, 0);
        assertTrue(past.getQuestion().getRevealAnswer());
        assertEquals("答案 11", past.getQuestion().getAnswer());
        assertFalse(past.getQuestion().getCurrent());

        // 当前题尚未作答：答案不下发
        when(questionMapper.selectById(13L)).thenReturn(question(13L));
        PracticeSessionRespDTO current = practiceService.viewQuestion(USER_ID, 99L, 2);
        assertFalse(current.getQuestion().getRevealAnswer());
        assertNull(current.getQuestion().getAnswer());
        assertTrue(current.getQuestion().getCurrent());
    }

    private void stubInsertProgress(Long roundId) {
        doAnswer(invocation -> {
            PracticeProgressDO inserted = invocation.getArgument(0);
            inserted.setId(roundId);
            return 1;
        }).when(progressMapper).insert(any(PracticeProgressDO.class));
    }

    private void stubQuestion(Long questionId) {
        when(questionMapper.selectById(questionId)).thenReturn(question(questionId));
    }

    private QuestionBankDO bank(Long id) {
        QuestionBankDO bank = new QuestionBankDO();
        bank.setId(id);
        bank.setUserId(USER_ID);
        bank.setDelFlag(0);
        return bank;
    }

    private QuestionDO question(Long id) {
        QuestionDO question = new QuestionDO();
        question.setId(id);
        question.setUserId(USER_ID);
        question.setContent("题目 " + id);
        question.setAnswer("答案 " + id);
        question.setDelFlag(0);
        return question;
    }

    private PracticeProgressDO progress(Long id, int currentIndex, String questionIds, String unknownIds) {
        PracticeProgressDO progress = new PracticeProgressDO();
        progress.setId(id);
        progress.setUserId(USER_ID);
        progress.setMode(PracticeServiceImpl.MODE_SEQUENTIAL);
        progress.setSource("BANK");
        progress.setQuestionIds(questionIds);
        progress.setCurrentIndex(currentIndex);
        progress.setAnsweredQuestionIds("[]");
        progress.setUnknownQuestionIds(unknownIds);
        return progress;
    }
}
