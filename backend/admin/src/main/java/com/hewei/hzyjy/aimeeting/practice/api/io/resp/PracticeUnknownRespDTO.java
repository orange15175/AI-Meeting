package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

/**
 * 「不会并查看答案」的返回：答案与解析 + 最新累计次数。
 */
@Data
public class PracticeUnknownRespDTO {

    private Long roundId;

    private Long questionId;

    /**
     * 该用户对该题的累计不会次数（含本次）。
     */
    private Integer unknownCount;

    /**
     * 本轮已点「不会」的题目数。
     */
    private Integer roundUnknownCount;

    /**
     * true 表示本轮此前已经记过一次，本次请求没有重复计数。
     */
    private Boolean alreadyMarked;

    private String answer;

    private String analysis;
}
