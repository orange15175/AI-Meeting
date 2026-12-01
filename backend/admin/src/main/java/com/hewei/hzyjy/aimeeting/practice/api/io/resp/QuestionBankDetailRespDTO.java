package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

import java.util.Date;

/**
 * 题库详情。
 */
@Data
public class QuestionBankDetailRespDTO {

    private Long id;

    private String name;

    private String description;

    private String category;

    private Integer questionCount;

    private Date createTime;

    private Date updateTime;
}
