package com.hewei.hzyjy.aimeeting.practice.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.WrongQuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.UserQuestionMasteryDO;
import com.hewei.hzyjy.aimeeting.practice.dao.model.QuestionMasteryView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 用户题目掌握数据 Mapper。
 *
 * <p>累计次数与掌握状态都用 INSERT ... ON DUPLICATE KEY UPDATE 原子更新，
 * 避免「先查再写」在两个并发请求下丢计数。</p>
 */
public interface UserQuestionMasteryMapper extends BaseMapper<UserQuestionMasteryDO> {

    @Insert("""
            INSERT INTO user_question_mastery
                (user_id, question_id, unknown_count, mastered, last_answered_at, create_time, update_time)
            VALUES (#{userId}, #{questionId}, 1, 0, NOW(), NOW(), NOW())
            ON DUPLICATE KEY UPDATE unknown_count    = unknown_count + 1,
                                    last_answered_at = NOW(),
                                    update_time      = NOW()
            """)
    int increaseUnknownCount(@Param("userId") Long userId, @Param("questionId") Long questionId);

    @Insert("""
            INSERT INTO user_question_mastery
                (user_id, question_id, unknown_count, mastered, last_answered_at, create_time, update_time)
            VALUES (#{userId}, #{questionId}, 0, 1, NOW(), NOW(), NOW())
            ON DUPLICATE KEY UPDATE mastered         = 1,
                                    last_answered_at = NOW(),
                                    update_time      = NOW()
            """)
    int markMastered(@Param("userId") Long userId, @Param("questionId") Long questionId);

    @Select("""
            <script>
            SELECT question_id AS questionId,
                   unknown_count AS unknownCount,
                   mastered      AS mastered
            FROM user_question_mastery
            WHERE user_id = #{userId}
              AND question_id IN
              <foreach collection="questionIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<QuestionMasteryView> listByUserAndQuestions(
            @Param("userId") Long userId,
            @Param("questionIds") Collection<Long> questionIds);

    /**
     * 错题本：累计点过「不会」且题目仍有效的记录，按不会次数倒序。
     */
    @Select("""
            SELECT m.question_id      AS questionId,
                   q.content          AS content,
                   q.answer           AS answer,
                   q.analysis         AS analysis,
                   q.category         AS category,
                   q.tags             AS tags,
                   q.difficulty       AS difficulty,
                   m.unknown_count    AS unknownCount,
                   m.mastered         AS mastered,
                   m.last_answered_at AS lastAnsweredAt
            FROM user_question_mastery m
            JOIN question q ON q.id = m.question_id AND q.del_flag = 0
            WHERE m.user_id = #{userId}
              AND m.unknown_count > 0
            ORDER BY m.unknown_count DESC, m.last_answered_at DESC, m.question_id ASC
            """)
    IPage<WrongQuestionRespDTO> pageWrongQuestions(IPage<WrongQuestionRespDTO> page, @Param("userId") Long userId);

    @Select("""
            SELECT m.question_id
            FROM user_question_mastery m
            JOIN question q ON q.id = m.question_id AND q.del_flag = 0
            WHERE m.user_id = #{userId}
              AND m.unknown_count > 0
            ORDER BY m.unknown_count DESC, m.last_answered_at DESC, m.question_id ASC
            """)
    List<Long> listWrongQuestionIds(@Param("userId") Long userId);

    @Select("""
            SELECT unknown_count
            FROM user_question_mastery
            WHERE user_id = #{userId} AND question_id = #{questionId}
            """)
    Integer findUnknownCount(@Param("userId") Long userId, @Param("questionId") Long questionId);
}
