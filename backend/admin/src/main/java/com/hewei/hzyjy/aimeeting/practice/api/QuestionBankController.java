package com.hewei.hzyjy.aimeeting.practice.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.common.convention.annotation.CurrentUser;
import com.hewei.hzyjy.aimeeting.common.convention.context.UserContext;
import com.hewei.hzyjy.aimeeting.common.convention.result.Result;
import com.hewei.hzyjy.aimeeting.common.convention.result.Results;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankCreateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankPageReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankUpdateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionSaveReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankDetailRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionImportResultRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.service.QuestionBankService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

/**
 * 刷题中心 - 个人题库接口。
 *
 * <p>用户身份一律取自登录上下文，路径里出现的 bankId / questionId 只做归属校验，
 * 前端不传 userId。</p>
 */
@Validated
@RestController
@RequestMapping("/api/ai-meeting/v1/question-banks")
@RequiredArgsConstructor
public class QuestionBankController {

    private static final MediaType XLSX_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final QuestionBankService questionBankService;

    @PostMapping
    public Result<QuestionBankRespDTO> createBank(
            @Valid @RequestBody QuestionBankCreateReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.createBank(currentUser.getUserId(), requestParam));
    }

    @GetMapping
    public Result<IPage<QuestionBankRespDTO>> pageBanks(
            QuestionBankPageReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.pageBanks(currentUser.getUserId(), requestParam));
    }

    /**
     * 导入模板下载。字面量路径 /template 比 /{bankId} 更精确，不会被当成题库 ID 解析。
     */
    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate() {
        byte[] content = questionBankService.buildImportTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("个人题库导入模板.xlsx", StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @GetMapping("/{bankId}")
    public Result<QuestionBankDetailRespDTO> getBank(
            @PathVariable Long bankId,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.getBank(currentUser.getUserId(), bankId));
    }

    @PutMapping("/{bankId}")
    public Result<Void> updateBank(
            @PathVariable Long bankId,
            @Valid @RequestBody QuestionBankUpdateReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        questionBankService.updateBank(currentUser.getUserId(), bankId, requestParam);
        return Results.success();
    }

    @DeleteMapping("/{bankId}")
    public Result<Void> deleteBank(
            @PathVariable Long bankId,
            @CurrentUser UserContext currentUser) {
        questionBankService.deleteBank(currentUser.getUserId(), bankId);
        return Results.success();
    }

    @GetMapping("/{bankId}/questions")
    public Result<IPage<QuestionRespDTO>> pageQuestions(
            @PathVariable Long bankId,
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.pageQuestions(currentUser.getUserId(), bankId, current, size));
    }

    @PostMapping("/{bankId}/questions")
    public Result<QuestionRespDTO> addQuestion(
            @PathVariable Long bankId,
            @Valid @RequestBody QuestionSaveReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.addQuestion(currentUser.getUserId(), bankId, requestParam));
    }

    @PutMapping("/{bankId}/questions/{questionId}")
    public Result<QuestionRespDTO> updateQuestion(
            @PathVariable Long bankId,
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionSaveReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(
                questionBankService.updateQuestion(currentUser.getUserId(), bankId, questionId, requestParam));
    }

    @DeleteMapping("/{bankId}/questions/{questionId}")
    public Result<Void> deleteQuestion(
            @PathVariable Long bankId,
            @PathVariable Long questionId,
            @CurrentUser UserContext currentUser) {
        questionBankService.deleteQuestion(currentUser.getUserId(), bankId, questionId);
        return Results.success();
    }

    /**
     * 追加导入 Excel：返回新增 / 重复 / 失败数量与逐行错误；有错误行时整份文件不入库。
     */
    @PostMapping(value = "/{bankId}/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<QuestionImportResultRespDTO> importQuestions(
            @PathVariable Long bankId,
            @RequestPart("file") MultipartFile file,
            @CurrentUser UserContext currentUser) {
        return Results.success(questionBankService.importExcel(currentUser.getUserId(), bankId, file));
    }
}
