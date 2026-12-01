package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

import java.util.Date;

/**
 * 题库列表项。
 */
@Data
public class QuestionBankRespDTO {

    private Long id;

    private String name;

    private String description;

    private String category;

    private Integer questionCount;

    /**
     * 该题库中用户累计「不会」过的题目数，用于列表上直观提示薄弱程度。
     */
    private Integer wrongQuestionCount;

    private Date createTime;

    private Date updateTime;
}
