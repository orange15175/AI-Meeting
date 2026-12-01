package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

/**
 * 刷题页面上的单题视图。
 *
 * <p>answer / analysis 只在 revealAnswer=true 时下发：用户点击「不会并查看答案」、
 * 或者回看本轮已经答过的题目时才可见，避免前端提前拿到答案。</p>
 */
@Data
public class PracticeQuestionRespDTO {

    /**
     * 本轮下标，从 0 开始。
     */
    private Integer index;

    private Long questionId;

    private String content;

    private String answer;

    private String analysis;

    private Boolean revealAnswer;

    private String category;

    private String tags;

    private String difficulty;

    /**
     * 历史累计不会次数（跨轮次累计）。
     */
    private Integer unknownCount;

    private Boolean mastered;

    /**
     * 是否为本轮当前待作答的题目；false 表示正在回看历史题目。
     */
    private Boolean current;
}
