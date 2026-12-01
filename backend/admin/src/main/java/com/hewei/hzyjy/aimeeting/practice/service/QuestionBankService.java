package com.hewei.hzyjy.aimeeting.practice.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankCreateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankPageReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankUpdateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionSaveReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankDetailRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionImportResultRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionRespDTO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 个人题库管理：题库 CRUD、题目 CRUD、Excel 导入与模板下载。
 *
 * <p>所有方法都以当前登录用户为边界，越权访问统一按“不存在”处理，不暴露他人题库是否存在。</p>
 */
public interface QuestionBankService {

    QuestionBankRespDTO createBank(Long userId, QuestionBankCreateReqDTO requestParam);

    IPage<QuestionBankRespDTO> pageBanks(Long userId, QuestionBankPageReqDTO requestParam);

    QuestionBankDetailRespDTO getBank(Long userId, Long bankId);

    void updateBank(Long userId, Long bankId, QuestionBankUpdateReqDTO requestParam);

    /**
     * 删除题库：题库与其题目一并软删除，用户题目掌握数据保留。
     */
    void deleteBank(Long userId, Long bankId);

    IPage<QuestionRespDTO> pageQuestions(Long userId, Long bankId, Integer current, Integer size);

    QuestionRespDTO addQuestion(Long userId, Long bankId, QuestionSaveReqDTO requestParam);

    QuestionRespDTO updateQuestion(Long userId, Long bankId, Long questionId, QuestionSaveReqDTO requestParam);

    void deleteQuestion(Long userId, Long bankId, Long questionId);

    QuestionImportResultRespDTO importExcel(Long userId, Long bankId, MultipartFile file);

    /**
     * 生成导入模板（xlsx 字节内容）。
     */
    byte[] buildImportTemplate();
}
