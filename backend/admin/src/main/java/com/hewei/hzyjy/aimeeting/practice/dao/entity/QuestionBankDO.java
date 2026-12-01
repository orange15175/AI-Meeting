package com.hewei.hzyjy.aimeeting.practice.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 个人题库。
 *
 * <p>题库归属用户，同一用户下题库名称唯一（由业务层校验）；删除采用软删除，
 * 便于历史掌握数据继续指向仍然存在的题库。</p>
 */
@Data
@TableName("question_bank")
public class QuestionBankDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("name")
    private String name;

    @TableField("description")
    private String description;

    @TableField("category")
    private String category;

    /**
     * ACTIVE / DISABLED；第一版只写入 ACTIVE，保留字段供后续下线题库使用。
     */
    @TableField("status")
    private String status;

    @TableField("create_time")
    private Date createTime;

    @TableField("update_time")
    private Date updateTime;

    @TableField("del_flag")
    private Integer delFlag;
}
