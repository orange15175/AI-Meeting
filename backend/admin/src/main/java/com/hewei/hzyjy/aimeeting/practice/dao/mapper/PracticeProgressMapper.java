package com.hewei.hzyjy.aimeeting.practice.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.PracticeProgressDO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 未完成刷题进度 Mapper。
 *
 * <p>「不会」和「过」都用条件更新（CAS）落地：只有读到的那一版进度被修改成功，
 * 才认为这次操作生效。前端重复点击、旧页面迟到请求都不会把同一道题记两次或跳两题。</p>
 */
public interface PracticeProgressMapper extends BaseMapper<PracticeProgressDO> {

    @Update("""
            UPDATE practice_progress
            SET unknown_question_ids = #{newJson},
                update_time = NOW()
            WHERE id = #{id}
              AND user_id = #{userId}
              AND (unknown_question_ids <=> #{expectedJson})
            """)
    int compareAndSetUnknown(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("expectedJson") String expectedJson,
            @Param("newJson") String newJson);

    @Update("""
            UPDATE practice_progress
            SET current_index = #{nextIndex},
                answered_question_ids = #{newAnsweredJson},
                update_time = NOW()
            WHERE id = #{id}
              AND user_id = #{userId}
              AND current_index = #{expectedIndex}
            """)
    int advance(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("expectedIndex") Integer expectedIndex,
            @Param("nextIndex") Integer nextIndex,
            @Param("newAnsweredJson") String newAnsweredJson);
}
