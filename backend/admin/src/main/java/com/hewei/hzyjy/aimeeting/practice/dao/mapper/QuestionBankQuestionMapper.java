package com.hewei.hzyjy.aimeeting.practice.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionBankQuestionDO;
import com.hewei.hzyjy.aimeeting.practice.dao.model.BankQuestionCount;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 题库题目关系 Mapper。
 *
 * <p>题目列表按 sort_order 排序，追加导入的题目天然排在后面；题目被软删除后
 * 关系行仍然保留（用于追溯），所有查询统一用 q.del_flag = 0 过滤。</p>
 */
public interface QuestionBankQuestionMapper extends BaseMapper<QuestionBankQuestionDO> {

    /**
     * 一次算出当前用户所有题库的题目数与不会题目数，避免列表页按题库逐条 COUNT。
     */
    @Select("""
            SELECT r.question_bank_id AS bankId,
                   COUNT(q.id)      AS questionCount,
                   SUM(CASE WHEN m.unknown_count > 0 THEN 1 ELSE 0 END) AS wrongCount
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            JOIN question_bank b ON b.id = r.question_bank_id AND b.del_flag = 0 AND b.user_id = #{userId}
            LEFT JOIN user_question_mastery m ON m.question_id = q.id AND m.user_id = #{userId}
            GROUP BY r.question_bank_id
            """)
    List<BankQuestionCount> countByUser(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(q.id)
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
            """)
    Integer countQuestions(@Param("bankId") Long bankId);

    /**
     * 题库内题目顺序：sort_order 优先，id 兜底，保证顺序稳定。
     */
    @Select("""
            SELECT q.id
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
            ORDER BY r.sort_order ASC, q.id ASC
            """)
    List<Long> listQuestionIds(@Param("bankId") Long bankId);

    /**
     * 已有题目的归一化题干摘要，用于导入去重。
     */
    @Select("""
            SELECT q.content_hash
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
            """)
    List<String> listContentHashes(@Param("bankId") Long bankId);

    @Select("SELECT COALESCE(MAX(sort_order), -1) FROM question_bank_question WHERE question_bank_id = #{bankId}")
    Integer maxSortOrder(@Param("bankId") Long bankId);

    /**
     * 题库内题目分页；返回的 unknownCount / mastered 由业务层按当前用户批量回填。
     */
    @Select("""
            SELECT q.id,
                   q.content,
                   q.answer,
                   q.analysis,
                   q.category,
                   q.tags,
                   q.difficulty,
                   r.sort_order AS sortOrder,
                   q.create_time AS createTime,
                   q.update_time AS updateTime
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
            ORDER BY r.sort_order ASC, q.id ASC
            """)
    IPage<QuestionRespDTO> pageQuestions(IPage<QuestionRespDTO> page, @Param("bankId") Long bankId);

    /**
     * 同一题库内除指定题目外是否已存在相同题干。
     */
    @Select("""
            SELECT COUNT(1)
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
              AND q.content_hash = #{contentHash}
              AND q.id <> #{excludeQuestionId}
            """)
    Integer countSameContent(
            @Param("bankId") Long bankId,
            @Param("contentHash") String contentHash,
            @Param("excludeQuestionId") Long excludeQuestionId);

    @Select("""
            SELECT COUNT(1)
            FROM question_bank_question r
            JOIN question q ON q.id = r.question_id AND q.del_flag = 0
            WHERE r.question_bank_id = #{bankId}
              AND q.content_hash = #{contentHash}
            """)
    Integer countContent(@Param("bankId") Long bankId, @Param("contentHash") String contentHash);
}
