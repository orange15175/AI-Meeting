package com.hewei.hzyjy.aimeeting.practice.dao.model;

import lombok.Data;

/**
 * 用户题目掌握数据投影，用于批量回填「不会次数 / 是否掌握」。
 */
@Data
public class QuestionMasteryView {

    private Long questionId;

    private Integer unknownCount;

    private Integer mastered;
}
