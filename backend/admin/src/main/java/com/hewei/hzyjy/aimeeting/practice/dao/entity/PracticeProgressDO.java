package com.hewei.hzyjy.aimeeting.practice.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 未完成刷题轮次，user_id 唯一：同一用户同时只保留一个未完成轮次。
 *
 * <p>question_ids 保存本轮已经确定的顺序（随机模式不能在恢复时重新随机）；
 * unknown_question_ids 既用于“同一轮同一道题只记一次不会”的幂等判断，
 * 也用于恢复时判断当前题是否已经显示过答案。</p>
 */
@Data
@TableName("practice_progress")
public class PracticeProgressDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("mode")
    private String mode;

    @TableField("source")
    private String source;

    @TableField("question_bank_ids")
    private String questionBankIds;

    @TableField("question_ids")
    private String questionIds;

    @TableField("current_index")
    private Integer currentIndex;

    @TableField("answered_question_ids")
    private String answeredQuestionIds;

    @TableField("unknown_question_ids")
    private String unknownQuestionIds;

    @TableField("create_time")
    private Date createTime;

    @TableField("update_time")
    private Date updateTime;
}
