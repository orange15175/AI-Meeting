package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

/**
 * Excel 导入结果。
 *
 * <p>只要存在错误行，整份文件都不入库（返回 success=false 和逐行原因），
 * 用户修正后重新上传即可；重复题目单独计数，不算失败。</p>
 */
@Data
public class QuestionImportResultRespDTO {

    private String fileName;

    /**
     * 实际参与解析的数据行数（表头与空行不计）。
     */
    private Integer totalRows;

    private Integer addedCount;

    private Integer duplicateCount;

    private Integer failedCount;

    private Boolean success;

    private String message;

    private java.util.List<QuestionImportErrorRespDTO> errors;
}
