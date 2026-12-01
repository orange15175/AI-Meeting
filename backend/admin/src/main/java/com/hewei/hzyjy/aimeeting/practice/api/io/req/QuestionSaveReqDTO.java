package com.hewei.hzyjy.aimeeting.practice.api.io.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑题目请求。
 *
 * <p>题目与答案为必填，解析、分类、标签、难度选填；第一版不支持图片、附件与选择题选项。</p>
 */
@Data
public class QuestionSaveReqDTO {

    @NotBlank(message = "题目不能为空")
    @Size(max = 2000, message = "题目长度不能超过 2000")
    private String content;

    @NotBlank(message = "答案不能为空")
    @Size(max = 5000, message = "答案长度不能超过 5000")
    private String answer;

    @Size(max = 5000, message = "解析长度不能超过 5000")
    private String analysis;

    @Size(max = 64, message = "分类长度不能超过 64")
    private String category;

    @Size(max = 256, message = "标签长度不能超过 256")
    private String tags;

    @Size(max = 16, message = "难度长度不能超过 16")
    private String difficulty;
}
