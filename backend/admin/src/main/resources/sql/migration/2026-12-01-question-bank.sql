-- 个人题库与刷题（刷题中心）相关表，MySQL 8.0+，utf8mb4。
-- 幂等脚本：可重复执行，不 DROP 任何表；已被删除的数据用 del_flag 软删除保留，
-- 保证用户题目掌握数据（不会次数 / 是否掌握）不会因为题库或题目删除而失效。
-- 设计说明：
--   1) question 归属用户，content_hash 存归一化题干摘要，用于同一题库内去重；
--   2) question_bank_question 负责任一题库内的题目成员关系与导入顺序，唯一键避免同题重复入队；
--   3) user_question_mastery 以 (user_id, question_id) 唯一，累计不会次数与掌握状态；
--   4) practice_progress 以 user_id 唯一，保证同一用户同时只有一个未完成刷题轮次。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `question_bank`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT          NOT NULL COMMENT '归属用户',
    `name`        VARCHAR(64)     NOT NULL COMMENT '题库名称',
    `description` VARCHAR(512)             DEFAULT NULL COMMENT '题库描述',
    `category`    VARCHAR(64)              DEFAULT NULL COMMENT '题库分类',
    `status`      VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态 ACTIVE/DISABLED',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `del_flag`    TINYINT         NOT NULL DEFAULT 0 COMMENT '删除标识 0：未删除 1：已删除',
    PRIMARY KEY (`id`),
    KEY `idx_question_bank_user` (`user_id`, `del_flag`, `update_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '个人题库';

CREATE TABLE IF NOT EXISTS `question`
(
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`          BIGINT          NOT NULL COMMENT '归属用户',
    `content`          TEXT            NOT NULL COMMENT '题目',
    `answer`           TEXT            NOT NULL COMMENT '答案',
    `analysis`         TEXT                     DEFAULT NULL COMMENT '解析',
    `category`         VARCHAR(64)              DEFAULT NULL COMMENT '分类',
    `tags`             VARCHAR(256)             DEFAULT NULL COMMENT '标签，逗号分隔',
    `difficulty`       VARCHAR(16)              DEFAULT NULL COMMENT '难度 EASY/MEDIUM/HARD',
    `content_hash`     CHAR(32)        NOT NULL COMMENT '归一化题干 MD5，用于同一题库内去重',
    `source_file_name` VARCHAR(255)             DEFAULT NULL COMMENT '导入来源文件名',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `del_flag`         TINYINT         NOT NULL DEFAULT 0 COMMENT '删除标识 0：未删除 1：已删除',
    PRIMARY KEY (`id`),
    KEY `idx_question_user_hash` (`user_id`, `content_hash`),
    KEY `idx_question_user_del` (`user_id`, `del_flag`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '个人题目';

CREATE TABLE IF NOT EXISTS `question_bank_question`
(
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `question_bank_id` BIGINT UNSIGNED NOT NULL COMMENT '题库ID',
    `question_id`      BIGINT UNSIGNED NOT NULL COMMENT '题目ID',
    `sort_order`       INT             NOT NULL DEFAULT 0 COMMENT '题库内顺序，追加导入的题目排在已有题目之后',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_bank_question` (`question_bank_id`, `question_id`),
    KEY `idx_bank_sort` (`question_bank_id`, `sort_order`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '题库题目关系';

CREATE TABLE IF NOT EXISTS `user_question_mastery`
(
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`          BIGINT          NOT NULL COMMENT '用户ID',
    `question_id`      BIGINT UNSIGNED NOT NULL COMMENT '题目ID',
    `unknown_count`    INT             NOT NULL DEFAULT 0 COMMENT '累计不会次数',
    `mastered`         TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已掌握 0：否 1：是',
    `last_answered_at` DATETIME                 DEFAULT NULL COMMENT '最后一次作答时间',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_question` (`user_id`, `question_id`),
    KEY `idx_mastery_user_unknown` (`user_id`, `unknown_count`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '用户题目掌握数据';

CREATE TABLE IF NOT EXISTS `practice_progress`
(
    `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`              BIGINT       NOT NULL COMMENT '用户ID',
    `mode`                 VARCHAR(16)  NOT NULL COMMENT '模式 SEQUENTIAL/RANDOM',
    `source`               VARCHAR(16)  NOT NULL DEFAULT 'BANK' COMMENT '来源 BANK/WRONG',
    `question_bank_ids`    VARCHAR(512)          DEFAULT NULL COMMENT '本轮题库ID，逗号分隔',
    `question_ids`         MEDIUMTEXT   NOT NULL COMMENT '本轮固定题目顺序，JSON 数组',
    `current_index`        INT          NOT NULL DEFAULT 0 COMMENT '当前题目下标，从 0 开始',
    `answered_question_ids` MEDIUMTEXT            DEFAULT NULL COMMENT '本轮已「过」的题目，JSON 数组',
    `unknown_question_ids` MEDIUMTEXT            DEFAULT NULL COMMENT '本轮已「不会」的题目，JSON 数组',
    `create_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_practice_progress_user` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '未完成刷题进度';
