package com.hewei.hzyjy.aimeeting.practice.dao.model;

import lombok.Data;

/**
 * 题库题目统计投影：题目总数与用户在该题库中「不会」过的题目数。
 */
@Data
public class BankQuestionCount {

    private Long bankId;

    private Integer questionCount;

    private Integer wrongCount;
}
