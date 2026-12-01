package com.hewei.hzyjy.aimeeting.practice.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hewei.hzyjy.aimeeting.common.convention.errorcode.BaseErrorCode;
import com.hewei.hzyjy.aimeeting.common.convention.exception.ClientException;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankCreateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankPageReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionBankUpdateReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.QuestionSaveReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankDetailRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionBankRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionImportErrorRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionImportResultRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionBankDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionBankQuestionDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionDO;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankQuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.UserQuestionMasteryMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.model.BankQuestionCount;
import com.hewei.hzyjy.aimeeting.practice.dao.model.QuestionMasteryView;
import com.hewei.hzyjy.aimeeting.practice.service.QuestionBankService;
import com.hewei.hzyjy.aimeeting.practice.support.QuestionExcelParser;
import com.hewei.hzyjy.aimeeting.practice.support.QuestionTextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 个人题库管理实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionBankServiceImpl implements QuestionBankService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_BANK_PAGE_SIZE = 12;
    private static final int DEFAULT_QUESTION_PAGE_SIZE = 10;

    private final QuestionBankMapper questionBankMapper;
    private final QuestionMapper questionMapper;
    private final QuestionBankQuestionMapper questionBankQuestionMapper;
    private final UserQuestionMasteryMapper masteryMapper;
    private final QuestionExcelParser questionExcelParser;

    @Override
    public QuestionBankRespDTO createBank(Long userId, QuestionBankCreateReqDTO requestParam) {
        String name = requireBankName(requestParam.getName());
        ensureNameAvailable(userId, name, null);
        Date now = new Date();
        QuestionBankDO bank = new QuestionBankDO();
        bank.setUserId(userId);
        bank.setName(name);
        bank.setDescription(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getDescription())));
        bank.setCategory(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getCategory())));
        bank.setStatus("ACTIVE");
        bank.setCreateTime(now);
        bank.setUpdateTime(now);
        bank.setDelFlag(0);
        questionBankMapper.insert(bank);

        QuestionBankRespDTO resp = new QuestionBankRespDTO();
        resp.setId(bank.getId());
        resp.setName(bank.getName());
        resp.setDescription(bank.getDescription());
        resp.setCategory(bank.getCategory());
        resp.setQuestionCount(0);
        resp.setWrongQuestionCount(0);
        resp.setCreateTime(now);
        resp.setUpdateTime(now);
        return resp;
    }

    @Override
    public IPage<QuestionBankRespDTO> pageBanks(Long userId, QuestionBankPageReqDTO requestParam) {
        long current = normalizeCurrent(requestParam == null ? null : requestParam.getCurrent());
        long size = normalizeSize(requestParam == null ? null : requestParam.getSize(), DEFAULT_BANK_PAGE_SIZE);
        String keyword = requestParam == null ? null : StrUtil.trimToNull(requestParam.getKeyword());

        Page<QuestionBankDO> page = new Page<>(current, size);
        IPage<QuestionBankDO> bankPage = questionBankMapper.selectPage(page, Wrappers.lambdaQuery(QuestionBankDO.class)
                .eq(QuestionBankDO::getUserId, userId)
                .eq(QuestionBankDO::getDelFlag, 0)
                .like(StrUtil.isNotBlank(keyword), QuestionBankDO::getName, keyword)
                .orderByDesc(QuestionBankDO::getUpdateTime)
                .orderByDesc(QuestionBankDO::getId));

        Map<Long, BankQuestionCount> counts = new HashMap<>();
        for (BankQuestionCount count : questionBankQuestionMapper.countByUser(userId)) {
            counts.put(count.getBankId(), count);
        }

        return bankPage.convert(bank -> {
            QuestionBankRespDTO resp = new QuestionBankRespDTO();
            resp.setId(bank.getId());
            resp.setName(bank.getName());
            resp.setDescription(bank.getDescription());
            resp.setCategory(bank.getCategory());
            BankQuestionCount count = counts.get(bank.getId());
            resp.setQuestionCount(count == null || count.getQuestionCount() == null ? 0 : count.getQuestionCount());
            resp.setWrongQuestionCount(count == null || count.getWrongCount() == null ? 0 : count.getWrongCount());
            resp.setCreateTime(bank.getCreateTime());
            resp.setUpdateTime(bank.getUpdateTime());
            return resp;
        });
    }

    @Override
    public QuestionBankDetailRespDTO getBank(Long userId, Long bankId) {
        QuestionBankDO bank = requireBank(userId, bankId);
        QuestionBankDetailRespDTO resp = new QuestionBankDetailRespDTO();
        resp.setId(bank.getId());
        resp.setName(bank.getName());
        resp.setDescription(bank.getDescription());
        resp.setCategory(bank.getCategory());
        Integer count = questionBankQuestionMapper.countQuestions(bankId);
        resp.setQuestionCount(count == null ? 0 : count);
        resp.setCreateTime(bank.getCreateTime());
        resp.setUpdateTime(bank.getUpdateTime());
        return resp;
    }

    @Override
    public void updateBank(Long userId, Long bankId, QuestionBankUpdateReqDTO requestParam) {
        requireBank(userId, bankId);
        String name = requireBankName(requestParam.getName());
        ensureNameAvailable(userId, name, bankId);
        questionBankMapper.update(null, Wrappers.lambdaUpdate(QuestionBankDO.class)
                .eq(QuestionBankDO::getId, bankId)
                .eq(QuestionBankDO::getUserId, userId)
                .set(QuestionBankDO::getName, name)
                .set(QuestionBankDO::getDescription, StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getDescription())))
                .set(QuestionBankDO::getCategory, StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getCategory())))
                .set(QuestionBankDO::getUpdateTime, new Date()));
    }

    /**
     * 删除题库：题库与其题目一并软删除，关系行和用户掌握数据保留。
     *
     * <p>不物理删除题目是实施计划 2.3 的要求：历史「不会次数」必须继续可追溯，
     * 只是不再出现在列表、刷题和错题本里（所有查询都带 q.del_flag = 0）。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBank(Long userId, Long bankId) {
        requireBank(userId, bankId);
        Date now = new Date();
        questionBankMapper.update(null, Wrappers.lambdaUpdate(QuestionBankDO.class)
                .eq(QuestionBankDO::getId, bankId)
                .eq(QuestionBankDO::getUserId, userId)
                .set(QuestionBankDO::getDelFlag, 1)
                .set(QuestionBankDO::getUpdateTime, now));

        List<Long> questionIds = questionBankQuestionMapper.listQuestionIds(bankId);
        if (!questionIds.isEmpty()) {
            questionMapper.update(null, Wrappers.lambdaUpdate(QuestionDO.class)
                    .in(QuestionDO::getId, questionIds)
                    .eq(QuestionDO::getUserId, userId)
                    .set(QuestionDO::getDelFlag, 1)
                    .set(QuestionDO::getUpdateTime, now));
        }
    }

    @Override
    public IPage<QuestionRespDTO> pageQuestions(Long userId, Long bankId, Integer current, Integer size) {
        requireBank(userId, bankId);
        Page<QuestionRespDTO> page = new Page<>(normalizeCurrent(current),
                normalizeSize(size, DEFAULT_QUESTION_PAGE_SIZE));
        IPage<QuestionRespDTO> result = questionBankQuestionMapper.pageQuestions(page, bankId);

        List<Long> questionIds = result.getRecords().stream()
                .map(QuestionRespDTO::getId)
                .filter(Objects::nonNull)
                .toList();
        if (!questionIds.isEmpty()) {
            Map<Long, QuestionMasteryView> masteryMap = new HashMap<>();
            for (QuestionMasteryView view : masteryMapper.listByUserAndQuestions(userId, questionIds)) {
                masteryMap.put(view.getQuestionId(), view);
            }
            for (QuestionRespDTO record : result.getRecords()) {
                QuestionMasteryView view = masteryMap.get(record.getId());
                record.setUnknownCount(view == null || view.getUnknownCount() == null ? 0 : view.getUnknownCount());
                record.setMastered(view != null && Integer.valueOf(1).equals(view.getMastered()));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionRespDTO addQuestion(Long userId, Long bankId, QuestionSaveReqDTO requestParam) {
        requireBank(userId, bankId);
        String content = QuestionTextNormalizer.cleanText(requestParam.getContent());
        if (StrUtil.isBlank(content)) {
            throw new ClientException("题目不能为空");
        }
        String contentHash = QuestionTextNormalizer.hash(content);
        if (questionBankQuestionMapper.countContent(bankId, contentHash) > 0) {
            throw new ClientException("同一题库中已存在相同题目");
        }

        QuestionDO question = new QuestionDO();
        applyQuestionFields(question, userId, requestParam, content, contentHash, null);
        Date now = new Date();
        question.setCreateTime(now);
        question.setUpdateTime(now);
        question.setDelFlag(0);
        questionMapper.insert(question);

        QuestionBankQuestionDO relation = new QuestionBankQuestionDO();
        relation.setQuestionBankId(bankId);
        relation.setQuestionId(question.getId());
        relation.setSortOrder(nextSortOrder(bankId));
        relation.setCreateTime(now);
        questionBankQuestionMapper.insert(relation);

        QuestionRespDTO resp = toQuestionResp(question, relation.getSortOrder());
        resp.setUnknownCount(0);
        resp.setMastered(false);
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionRespDTO updateQuestion(Long userId, Long bankId, Long questionId, QuestionSaveReqDTO requestParam) {
        requireBank(userId, bankId);
        QuestionDO question = requireQuestion(userId, bankId, questionId);

        String content = QuestionTextNormalizer.cleanText(requestParam.getContent());
        if (StrUtil.isBlank(content)) {
            throw new ClientException("题目不能为空");
        }
        String contentHash = QuestionTextNormalizer.hash(content);
        if (questionBankQuestionMapper.countSameContent(bankId, contentHash, questionId) > 0) {
            throw new ClientException("同一题库中已存在相同题目");
        }
        applyQuestionFields(question, userId, requestParam, content, contentHash, question.getSourceFileName());
        question.setUpdateTime(new Date());
        questionMapper.updateById(question);

        QuestionRespDTO resp = toQuestionResp(question, null);
        QuestionMasteryView mastery = masteryMapper.listByUserAndQuestions(userId, List.of(questionId)).stream()
                .findFirst()
                .orElse(null);
        resp.setUnknownCount(mastery == null || mastery.getUnknownCount() == null ? 0 : mastery.getUnknownCount());
        resp.setMastered(mastery != null && Integer.valueOf(1).equals(mastery.getMastered()));
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestion(Long userId, Long bankId, Long questionId) {
        requireBank(userId, bankId);
        requireQuestion(userId, bankId, questionId);
        questionMapper.update(null, Wrappers.lambdaUpdate(QuestionDO.class)
                .eq(QuestionDO::getId, questionId)
                .eq(QuestionDO::getUserId, userId)
                .set(QuestionDO::getDelFlag, 1)
                .set(QuestionDO::getUpdateTime, new Date()));
    }

    /**
     * 导入 Excel：先整体校验，只要有错误行就一行都不入库。
     *
     * <p>实施计划 5.2 选择“错误文件不入库，修正后重新上传”的完整回滚方式，
     * 因此这里不做部分导入，避免用户拿到的题库处于“导入了一半”的中间态。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public QuestionImportResultRespDTO importExcel(Long userId, Long bankId, MultipartFile file) {
        requireBank(userId, bankId);
        if (file == null || file.isEmpty()) {
            throw new ClientException("请选择要导入的 Excel 文件");
        }
        String fileName = StrUtil.blankToDefault(file.getOriginalFilename(), "导入文件.xlsx");
        QuestionExcelParser.ParsedExcel parsed;
        try (InputStream inputStream = file.getInputStream()) {
            parsed = questionExcelParser.parse(inputStream, fileName);
        } catch (IOException ex) {
            throw new ClientException("读取上传文件失败", ex, BaseErrorCode.CLIENT_ERROR);
        }

        QuestionImportResultRespDTO result = new QuestionImportResultRespDTO();
        result.setFileName(fileName);
        result.setTotalRows(parsed.totalRows());
        result.setErrors(parsed.errors());

        if (!parsed.errors().isEmpty()) {
            result.setAddedCount(0);
            result.setDuplicateCount(0);
            result.setFailedCount(parsed.errors().size());
            result.setSuccess(false);
            QuestionImportErrorRespDTO first = parsed.errors().get(0);
            result.setMessage("共 " + parsed.errors().size() + " 行存在问题（首个错误在第 "
                    + first.getRowNumber() + " 行：" + first.getReason() + "），整份文件未导入");
            return result;
        }

        Set<String> existingHashes = new HashSet<>(questionBankQuestionMapper.listContentHashes(bankId));
        int sortOrder = nextSortOrder(bankId);
        int added = 0;
        int duplicate = 0;
        Date now = new Date();
        for (QuestionExcelParser.ParsedRow row : parsed.rows()) {
            String contentHash = QuestionTextNormalizer.hash(row.content());
            if (!existingHashes.add(contentHash)) {
                // 同一文件内重复、或与题库已有题目重复，都不再插入。
                duplicate++;
                continue;
            }
            QuestionDO question = new QuestionDO();
            question.setUserId(userId);
            question.setContent(row.content());
            question.setAnswer(row.answer());
            question.setAnalysis(row.analysis());
            question.setCategory(row.category());
            question.setTags(row.tags());
            question.setDifficulty(row.difficulty());
            question.setContentHash(contentHash);
            question.setSourceFileName(StrUtil.maxLength(fileName, 250));
            question.setCreateTime(now);
            question.setUpdateTime(now);
            question.setDelFlag(0);
            questionMapper.insert(question);

            QuestionBankQuestionDO relation = new QuestionBankQuestionDO();
            relation.setQuestionBankId(bankId);
            relation.setQuestionId(question.getId());
            relation.setSortOrder(sortOrder++);
            relation.setCreateTime(now);
            questionBankQuestionMapper.insert(relation);
            added++;
        }

        result.setAddedCount(added);
        result.setDuplicateCount(duplicate);
        result.setFailedCount(0);
        result.setSuccess(true);
        result.setMessage(parsed.totalRows() == 0
                ? "文件中没有可导入的数据行"
                : "导入完成：新增 " + added + " 道，重复 " + duplicate + " 道");
        log.info("题库导入完成 bankId={} userId={} added={} duplicate={}", bankId, userId, added, duplicate);
        return result;
    }

    @Override
    public byte[] buildImportTemplate() {
        String[] headers = {"题目", "答案", "解析", "分类", "标签", "难度"};
        String[][] samples = {
                {"Java 中 ArrayList 和 LinkedList 的区别是什么？",
                        "ArrayList 基于数组，随机访问快、增删需移动元素；LinkedList 基于双向链表，增删快、随机访问需遍历。",
                        "可以从底层结构、时间复杂度、内存占用三个角度回答。",
                        "Java 集合", "集合,基础", "EASY"},
                {"Spring 事务在什么情况下会失效？",
                        "同类内部方法自调用、方法非 public、异常被吞掉、传播行为配置不当、多数据源未统一事务管理器等。",
                        "结合 AOP 代理机制说明为什么自调用不生效。",
                        "Spring", "事务,AOP", "MEDIUM"}
        };
        String[] notes = {
                "1. 一行代表一道题，第一行为表头，请不要修改表头文字。",
                "2. 题目、答案为必填列；解析、分类、标签、难度可以留空。",
                "3. 难度支持 EASY / MEDIUM / HARD，也支持填写 简单 / 中等 / 困难。",
                "4. 空行会被自动忽略；同一题库内题干重复的题目不会重复导入。",
                "5. 第一版不支持图片、附件与选择题选项，选项请写在答案里。",
                "6. 只要有一行格式错误，整份文件都不会导入，按提示修正后重新上传即可。"
        };

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("题目");
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int index = 0; index < headers.length; index++) {
                Cell cell = headerRow.createCell(index);
                cell.setCellValue(headers[index]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(index, 32 * 256);
            }
            for (int rowIndex = 0; rowIndex < samples.length; rowIndex++) {
                Row row = sheet.createRow(rowIndex + 1);
                for (int columnIndex = 0; columnIndex < samples[rowIndex].length; columnIndex++) {
                    row.createCell(columnIndex).setCellValue(samples[rowIndex][columnIndex]);
                }
            }

            Sheet helpSheet = workbook.createSheet("填写说明");
            for (int index = 0; index < notes.length; index++) {
                helpSheet.createRow(index).createCell(0).setCellValue(notes[index]);
            }
            helpSheet.setColumnWidth(0, 90 * 256);

            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new ClientException("生成导入模板失败", ex, BaseErrorCode.SERVICE_ERROR);
        }
    }

    private void applyQuestionFields(
            QuestionDO question,
            Long userId,
            QuestionSaveReqDTO requestParam,
            String content,
            String contentHash,
            String sourceFileName) {
        question.setUserId(userId);
        question.setContent(content);
        question.setAnswer(requestParam.getAnswer().trim());
        question.setAnalysis(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getAnalysis())));
        question.setCategory(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getCategory())));
        question.setTags(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getTags())));
        question.setDifficulty(StrUtil.emptyToNull(StrUtil.trimToEmpty(requestParam.getDifficulty())));
        question.setContentHash(contentHash);
        question.setSourceFileName(sourceFileName);
    }

    private QuestionRespDTO toQuestionResp(QuestionDO question, Integer sortOrder) {
        QuestionRespDTO resp = new QuestionRespDTO();
        resp.setId(question.getId());
        resp.setContent(question.getContent());
        resp.setAnswer(question.getAnswer());
        resp.setAnalysis(question.getAnalysis());
        resp.setCategory(question.getCategory());
        resp.setTags(question.getTags());
        resp.setDifficulty(question.getDifficulty());
        resp.setSortOrder(sortOrder);
        resp.setCreateTime(question.getCreateTime());
        resp.setUpdateTime(question.getUpdateTime());
        return resp;
    }

    private int nextSortOrder(Long bankId) {
        Integer max = questionBankQuestionMapper.maxSortOrder(bankId);
        return max == null ? 0 : max + 1;
    }

    private String requireBankName(String rawName) {
        String name = StrUtil.trimToEmpty(rawName);
        if (name.isEmpty()) {
            throw new ClientException("题库名称不能为空");
        }
        if (name.length() > 64) {
            throw new ClientException("题库名称长度不能超过 64");
        }
        return name;
    }

    private void ensureNameAvailable(Long userId, String name, Long excludeBankId) {
        Long count = questionBankMapper.selectCount(Wrappers.lambdaQuery(QuestionBankDO.class)
                .eq(QuestionBankDO::getUserId, userId)
                .eq(QuestionBankDO::getDelFlag, 0)
                .eq(QuestionBankDO::getName, name)
                .ne(excludeBankId != null, QuestionBankDO::getId, excludeBankId));
        if (count != null && count > 0) {
            throw new ClientException("已存在同名题库，请换一个名称");
        }
    }

    private QuestionBankDO requireBank(Long userId, Long bankId) {
        if (bankId == null) {
            throw new ClientException("题库不存在");
        }
        QuestionBankDO bank = questionBankMapper.selectOne(Wrappers.lambdaQuery(QuestionBankDO.class)
                .eq(QuestionBankDO::getId, bankId)
                .eq(QuestionBankDO::getUserId, userId)
                .eq(QuestionBankDO::getDelFlag, 0));
        if (bank == null) {
            throw new ClientException("题库不存在或无访问权限");
        }
        return bank;
    }

    private QuestionDO requireQuestion(Long userId, Long bankId, Long questionId) {
        QuestionBankQuestionDO relation = questionBankQuestionMapper.selectOne(
                Wrappers.lambdaQuery(QuestionBankQuestionDO.class)
                        .eq(QuestionBankQuestionDO::getQuestionBankId, bankId)
                        .eq(QuestionBankQuestionDO::getQuestionId, questionId));
        if (relation == null) {
            throw new ClientException("题目不存在或不属于该题库");
        }
        QuestionDO question = questionMapper.selectOne(Wrappers.lambdaQuery(QuestionDO.class)
                .eq(QuestionDO::getId, questionId)
                .eq(QuestionDO::getUserId, userId)
                .eq(QuestionDO::getDelFlag, 0));
        if (question == null) {
            throw new ClientException("题目不存在或已删除");
        }
        return question;
    }

    private long normalizeCurrent(Integer current) {
        return current == null || current < 1 ? 1 : current;
    }

    private long normalizeSize(Integer size, int defaultSize) {
        if (size == null || size < 1) {
            return defaultSize;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
