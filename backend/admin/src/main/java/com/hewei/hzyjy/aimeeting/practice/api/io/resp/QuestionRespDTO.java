package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

import java.util.Date;

/**
 * 题目列表项 / 题目详情。
 */
@Data
public class QuestionRespDTO {

    private Long id;

    private String content;

    private String answer;

    private String analysis;

    private String category;

    private String tags;

    private String difficulty;

    private Integer sortOrder;

    /**
     * 当前用户对该题的历史累计不会次数。
     */
    private Integer unknownCount;

    /**
     * 当前用户是否已经点击过「过」。
     */
    private Boolean mastered;

    private Date createTime;

    private Date updateTime;
}
