package com.hewei.hzyjy.aimeeting.practice.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 个人题目。
 *
 * <p>题目与题库通过 question_bank_question 建立关系，题库内的展示顺序放在关系表上；
 * content_hash 是归一化题干（全角半角、空白、大小写统一后）的 MD5，用于同一题库内去重。</p>
 */
@Data
@TableName("question")
public class QuestionDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("content")
    private String content;

    @TableField("answer")
    private String answer;

    @TableField("analysis")
    private String analysis;

    @TableField("category")
    private String category;

    @TableField("tags")
    private String tags;

    /**
     * EASY / MEDIUM / HARD；导入时会把「简单 / 中等 / 困难」等中文写法归一化。
     */
    @TableField("difficulty")
    private String difficulty;

    @TableField("content_hash")
    private String contentHash;

    @TableField("source_file_name")
    private String sourceFileName;

    @TableField("create_time")
    private Date createTime;

    @TableField("update_time")
    private Date updateTime;

    @TableField("del_flag")
    private Integer delFlag;
}
