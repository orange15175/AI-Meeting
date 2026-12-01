package com.hewei.hzyjy.aimeeting.practice.api.io.req;

import lombok.Data;

/**
 * 题库列表分页查询请求。
 */
@Data
public class QuestionBankPageReqDTO {

    private Integer current = 1;

    private Integer size = 12;

    /**
     * 按题库名称模糊搜索，可空。
     */
    private String keyword;
}
