package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Excel 导入的逐行错误，行号与用户在 Excel 中看到的行号一致（表头为第 1 行）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuestionImportErrorRespDTO {

    private Integer rowNumber;

    private String reason;
}
