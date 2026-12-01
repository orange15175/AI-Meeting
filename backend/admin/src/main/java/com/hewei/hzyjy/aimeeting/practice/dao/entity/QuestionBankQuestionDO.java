package com.hewei.hzyjy.aimeeting.practice.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 题库与题目的关系，sort_order 保持导入顺序；追加导入的题目排在已有题目之后。
 *
 * <p>题目软删除后关系行保留，用于追溯题目曾经属于哪个题库。</p>
 */
@Data
@TableName("question_bank_question")
public class QuestionBankQuestionDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("question_bank_id")
    private Long questionBankId;

    @TableField("question_id")
    private Long questionId;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("create_time")
    private Date createTime;
}
