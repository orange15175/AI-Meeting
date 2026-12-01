package com.hewei.hzyjy.aimeeting.practice.api.io.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改题库请求；只允许修改名称、描述与分类。
 */
@Data
public class QuestionBankUpdateReqDTO {

    @NotBlank(message = "题库名称不能为空")
    @Size(max = 64, message = "题库名称长度不能超过 64")
    private String name;

    @Size(max = 512, message = "题库描述长度不能超过 512")
    private String description;

    @Size(max = 64, message = "题库分类长度不能超过 64")
    private String category;
}
