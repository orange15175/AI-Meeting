package com.hewei.hzyjy.aimeeting.practice.api.io.req;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 开始刷题请求：选择一个或多个题库，并决定顺序 / 随机。
 */
@Data
public class PracticeStartReqDTO {

    @NotEmpty(message = "请至少选择一个题库")
    private List<Long> bankIds;

    /**
     * SEQUENTIAL（顺序） / RANDOM（随机）；缺省为顺序。
     */
    private String mode;
}
