package com.hewei.hzyjy.aimeeting.practice.api.io.req;

import lombok.Data;

import java.util.List;

/**
 * 从错题本开始刷题。
 *
 * <p>不传 questionIds 表示把当前用户的全部错题纳入本轮；传入时只刷选中的错题。</p>
 */
@Data
public class WrongPracticeStartReqDTO {

    private List<Long> questionIds;

    /**
     * SEQUENTIAL / RANDOM；缺省为顺序（按不会次数从高到低）。
     */
    private String mode;
}
