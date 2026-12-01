package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

/**
 * 刷题轮次视图：进度 + 当前（或指定下标的）题目。
 */
@Data
public class PracticeSessionRespDTO {

    private Long roundId;

    /**
     * SEQUENTIAL / RANDOM。
     */
    private String mode;

    /**
     * BANK / WRONG。
     */
    private String source;

    private Integer currentIndex;

    private Integer total;

    private Integer answeredCount;

    /**
     * 本轮已经点过「不会」的题目数。
     */
    private Integer unknownCount;

    private Boolean finished;

    private PracticeQuestionRespDTO question;
}
