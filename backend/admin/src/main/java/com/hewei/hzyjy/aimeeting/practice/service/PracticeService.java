package com.hewei.hzyjy.aimeeting.practice.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.PracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.WrongPracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticePassRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeSessionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeUnknownRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.WrongQuestionRespDTO;

/**
 * 刷题：轮次创建、进度恢复、不会 / 过、错题本。
 *
 * <p>同一用户同时只有一个未完成轮次，重新开始会覆盖旧进度；轮次内的题目顺序在创建时固定，
 * 随机模式恢复后不会重新随机。</p>
 */
public interface PracticeService {

    PracticeSessionRespDTO startRound(Long userId, PracticeStartReqDTO requestParam);

    PracticeSessionRespDTO startWrongRound(Long userId, WrongPracticeStartReqDTO requestParam);

    /**
     * 当前未完成轮次；没有时返回 null。
     */
    PracticeSessionRespDTO currentRound(Long userId);

    /**
     * 查看本轮指定下标的题目：当前题尚未作答，答案不下发；回看已答题目时答案可见。
     */
    PracticeSessionRespDTO viewQuestion(Long userId, Long roundId, Integer index);

    PracticeUnknownRespDTO markUnknown(Long userId, Long roundId);

    PracticePassRespDTO markPass(Long userId, Long roundId);

    IPage<WrongQuestionRespDTO> pageWrongQuestions(Long userId, Integer current, Integer size);
}
