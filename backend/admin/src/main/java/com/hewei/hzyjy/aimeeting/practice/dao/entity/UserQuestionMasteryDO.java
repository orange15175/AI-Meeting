package com.hewei.hzyjy.aimeeting.practice.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 用户对题目的累计掌握数据，user_id + question_id 唯一。
 *
 * <p>「不会并查看答案」只累加 unknown_count；「过」只把 mastered 置为 1，
 * 不清空 unknown_count，因此错题本仍然保留这道题的历史。</p>
 */
@Data
@TableName("user_question_mastery")
public class UserQuestionMasteryDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("question_id")
    private Long questionId;

    @TableField("unknown_count")
    private Integer unknownCount;

    @TableField("mastered")
    private Integer mastered;

    @TableField("last_answered_at")
    private Date lastAnsweredAt;

    @TableField("create_time")
    private Date createTime;

    @TableField("update_time")
    private Date updateTime;
}
