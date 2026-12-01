package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

import java.util.Date;

/**
 * 错题本条目：按用户累计不会次数倒序。
 */
@Data
public class WrongQuestionRespDTO {

    private Long questionId;

    private String content;

    private String answer;

    private String analysis;

    private String category;

    private String tags;

    private String difficulty;

    private Integer unknownCount;

    private Boolean mastered;

    private Date lastAnsweredAt;
}
