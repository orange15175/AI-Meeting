package com.hewei.hzyjy.aimeeting.practice.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hewei.hzyjy.aimeeting.common.convention.exception.ClientException;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.PracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.WrongPracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticePassRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeQuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeSessionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeUnknownRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.WrongQuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.PracticeProgressDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionBankDO;
import com.hewei.hzyjy.aimeeting.practice.dao.entity.QuestionDO;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.PracticeProgressMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionBankQuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.QuestionMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.mapper.UserQuestionMasteryMapper;
import com.hewei.hzyjy.aimeeting.practice.dao.model.QuestionMasteryView;
import com.hewei.hzyjy.aimeeting.practice.service.PracticeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 刷题实现。
 *
 * <p>几个关键约束：
 * <ul>
 *     <li>同一用户同时只有一个未完成轮次（practice_progress.user_id 唯一），重新开始会覆盖旧进度；</li>
 *     <li>轮次题目顺序在创建时写死，随机模式恢复后不会重新随机；</li>
 *     <li>「不会」和「过」都用条件更新做幂等，重复请求不会重复计数或连跳两题；</li>
 *     <li>当前题的答案不下发，只有点过「不会」或回看已答题目时才返回答案与解析。</li>
 * </ul></p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PracticeServiceImpl implements PracticeService {

    public static final String MODE_SEQUENTIAL = "SEQUENTIAL";
    public static final String MODE_RANDOM = "RANDOM";
    private static final String SOURCE_BANK = "BANK";
    private static final String SOURCE_WRONG = "WRONG";
    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 10;

    private final QuestionBankMapper questionBankMapper;
    private final QuestionMapper questionMapper;
    private final QuestionBankQuestionMapper questionBankQuestionMapper;
    private final UserQuestionMasteryMapper masteryMapper;
    private final PracticeProgressMapper progressMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PracticeSessionRespDTO startRound(Long userId, PracticeStartReqDTO requestParam) {
        List<Long> bankIds = requestParam == null || requestParam.getBankIds() == null
                ? List.of()
                : requestParam.getBankIds().stream().filter(Objects::nonNull).distinct().toList();
        if (bankIds.isEmpty()) {
            throw new ClientException("请至少选择一个题库");
        }
        List<QuestionBankDO> banks = questionBankMapper.selectList(Wrappers.lambdaQuery(QuestionBankDO.class)
                .in(QuestionBankDO::getId, bankIds)
                .eq(QuestionBankDO::getUserId, userId)
                .eq(QuestionBankDO::getDelFlag, 0));
        if (banks.size() != bankIds.size()) {
            throw new ClientException("题库不存在或无访问权限");
        }

        // 顺序模式按用户选择的题库顺序合并，每个题库内部保持题目顺序；跨题库重复题目只保留首次出现。
        LinkedHashSet<Long> merged = new LinkedHashSet<>();
        for (Long bankId : bankIds) {
            merged.addAll(questionBankQuestionMapper.listQuestionIds(bankId));
        }
        if (merged.isEmpty()) {
            throw new ClientException("所选题库暂无题目，请先导入题目");
        }
        List<Long> questionIds = new ArrayList<>(merged);
        String mode = normalizeMode(requestParam.getMode());
        if (MODE_RANDOM.equals(mode)) {
            Collections.shuffle(questionIds, ThreadLocalRandom.current());
        }
        PracticeProgressDO progress = saveProgress(userId, mode, SOURCE_BANK, bankIds, questionIds);
        log.info("创建刷题轮次 userId={} roundId={} mode={} total={}", userId, progress.getId(), mode, questionIds.size());
        return buildSession(userId, progress, 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PracticeSessionRespDTO startWrongRound(Long userId, WrongPracticeStartReqDTO requestParam) {
        List<Long> wrongQuestionIds = masteryMapper.listWrongQuestionIds(userId);
        if (wrongQuestionIds.isEmpty()) {
            throw new ClientException("错题本暂无题目");
        }
        List<Long> selected = requestParam == null || requestParam.getQuestionIds() == null
                ? List.of()
                : requestParam.getQuestionIds().stream().filter(Objects::nonNull).distinct().toList();
        // 错题本自带“不会次数倒序”的顺序，选中筛选时也沿用这个顺序。
        List<Long> questionIds = selected.isEmpty()
                ? new ArrayList<>(wrongQuestionIds)
                : wrongQuestionIds.stream().filter(selected::contains).collect(Collectors.toCollection(ArrayList::new));
        if (questionIds.isEmpty()) {
            throw new ClientException("所选题目不在错题本中");
        }
        String mode = normalizeMode(requestParam == null ? null : requestParam.getMode());
        if (MODE_RANDOM.equals(mode)) {
            Collections.shuffle(questionIds, ThreadLocalRandom.current());
        }
        PracticeProgressDO progress = saveProgress(userId, mode, SOURCE_WRONG, null, questionIds);
        log.info("创建错题刷题轮次 userId={} roundId={} total={}", userId, progress.getId(), questionIds.size());
        return buildSession(userId, progress, 0);
    }

    @Override
    public PracticeSessionRespDTO currentRound(Long userId) {
        PracticeProgressDO progress = findProgress(userId);
        if (progress == null) {
            return null;
        }
        List<Long> questionIds = parseIds(progress.getQuestionIds());
        if (questionIds.isEmpty()) {
            // 题目被全部删除的残留进度，直接清理，避免前端卡在“恢复中”。
            progressMapper.deleteById(progress.getId());
            return null;
        }
        return buildSession(userId, progress, progress.getCurrentIndex());
    }

    @Override
    public PracticeSessionRespDTO viewQuestion(Long userId, Long roundId, Integer index) {
        PracticeProgressDO progress = requireProgress(userId, roundId);
        List<Long> questionIds = parseIds(progress.getQuestionIds());
        if (questionIds.isEmpty()) {
            progressMapper.deleteById(progress.getId());
            return null;
        }
        return buildSession(userId, progress, clampIndex(index, questionIds.size()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PracticeUnknownRespDTO markUnknown(Long userId, Long roundId) {
        PracticeProgressDO progress = requireProgress(userId, roundId);
        List<Long> questionIds = parseIds(progress.getQuestionIds());
        int index = clampIndex(progress.getCurrentIndex(), questionIds.size());
        Long questionId = questionIds.get(index);

        List<Long> unknownIds = parseIds(progress.getUnknownQuestionIds());
        boolean alreadyMarked = unknownIds.contains(questionId);
        int roundUnknownCount = unknownIds.size();

        if (!alreadyMarked) {
            List<Long> newUnknownIds = new ArrayList<>(unknownIds);
            newUnknownIds.add(questionId);
            int updated = progressMapper.compareAndSetUnknown(
                    progress.getId(), userId, progress.getUnknownQuestionIds(), toJson(newUnknownIds));
            if (updated == 1) {
                masteryMapper.increaseUnknownCount(userId, questionId);
                roundUnknownCount = newUnknownIds.size();
            } else {
                // 并发或重复请求：另一个请求已经记过这道题，这里不再累计，读回真实状态。
                alreadyMarked = true;
                PracticeProgressDO latest = progressMapper.selectById(progress.getId());
                roundUnknownCount = latest == null ? roundUnknownCount : parseIds(latest.getUnknownQuestionIds()).size();
            }
        }

        QuestionDO question = questionMapper.selectById(questionId);
        if (question == null || question.getDelFlag() == null || question.getDelFlag() != 0) {
            throw new ClientException("题目已被删除，请重新开始刷题");
        }
        Integer totalUnknown = masteryMapper.findUnknownCount(userId, questionId);

        PracticeUnknownRespDTO resp = new PracticeUnknownRespDTO();
        resp.setRoundId(progress.getId());
        resp.setQuestionId(questionId);
        resp.setUnknownCount(totalUnknown == null ? 1 : totalUnknown);
        resp.setRoundUnknownCount(roundUnknownCount);
        resp.setAlreadyMarked(alreadyMarked);
        resp.setAnswer(question.getAnswer());
        resp.setAnalysis(question.getAnalysis());
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PracticePassRespDTO markPass(Long userId, Long roundId) {
        PracticeProgressDO progress = requireProgress(userId, roundId);
        List<Long> questionIds = parseIds(progress.getQuestionIds());
        int index = clampIndex(progress.getCurrentIndex(), questionIds.size());
        Long questionId = questionIds.get(index);

        List<Long> answeredIds = new ArrayList<>(parseIds(progress.getAnsweredQuestionIds()));
        if (!answeredIds.contains(questionId)) {
            answeredIds.add(questionId);
        }
        int nextIndex = index + 1;

        PracticePassRespDTO resp = new PracticePassRespDTO();
        resp.setPassedQuestionId(questionId);

        int updated = progressMapper.advance(
                progress.getId(), userId, index, nextIndex, toJson(answeredIds));
        if (updated == 0) {
            // 重复点击「过」或旧页面迟到：不再标记掌握，直接返回当前真实进度。
            PracticeProgressDO latest = findProgress(userId);
            if (latest == null) {
                resp.setFinished(true);
                return resp;
            }
            resp.setFinished(false);
            resp.setSession(buildSession(userId, latest, latest.getCurrentIndex()));
            return resp;
        }

        masteryMapper.markMastered(userId, questionId);
        if (nextIndex >= questionIds.size()) {
            // 本轮刷完：清理未完成进度，历史掌握数据保留。
            progressMapper.deleteById(progress.getId());
            resp.setFinished(true);
            return resp;
        }
        progress.setCurrentIndex(nextIndex);
        progress.setAnsweredQuestionIds(toJson(answeredIds));
        resp.setFinished(false);
        resp.setSession(buildSession(userId, progress, nextIndex));
        return resp;
    }

    @Override
    public IPage<WrongQuestionRespDTO> pageWrongQuestions(Long userId, Integer current, Integer size) {
        long pageNum = current == null || current < 1 ? 1 : current;
        long pageSize = size == null || size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return masteryMapper.pageWrongQuestions(new Page<>(pageNum, pageSize), userId);
    }

    private PracticeProgressDO saveProgress(
            Long userId,
            String mode,
            String source,
            List<Long> bankIds,
            List<Long> questionIds) {
        // 用户同时只能有一个未完成轮次：重新开始时覆盖旧进度（实施计划 10.2）。
        progressMapper.delete(Wrappers.lambdaQuery(PracticeProgressDO.class)
                .eq(PracticeProgressDO::getUserId, userId));
        Date now = new Date();
        PracticeProgressDO progress = new PracticeProgressDO();
        progress.setUserId(userId);
        progress.setMode(mode);
        progress.setSource(source);
        progress.setQuestionBankIds(bankIds == null || bankIds.isEmpty()
                ? null
                : bankIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        progress.setQuestionIds(toJson(questionIds));
        progress.setCurrentIndex(0);
        progress.setAnsweredQuestionIds("[]");
        progress.setUnknownQuestionIds("[]");
        progress.setCreateTime(now);
        progress.setUpdateTime(now);
        progressMapper.insert(progress);
        return progress;
    }

    private PracticeSessionRespDTO buildSession(Long userId, PracticeProgressDO progress, int index) {
        List<Long> questionIds = parseIds(progress.getQuestionIds());
        if (questionIds.isEmpty()) {
            throw new ClientException("本轮题目已失效，请重新开始刷题");
        }
        int safeIndex = clampIndex(index, questionIds.size());
        PracticeSessionRespDTO resp = new PracticeSessionRespDTO();
        resp.setRoundId(progress.getId());
        resp.setMode(progress.getMode());
        resp.setSource(progress.getSource());
        resp.setCurrentIndex(progress.getCurrentIndex() == null ? 0 : progress.getCurrentIndex());
        resp.setTotal(questionIds.size());
        resp.setAnsweredCount(parseIds(progress.getAnsweredQuestionIds()).size());
        resp.setUnknownCount(parseIds(progress.getUnknownQuestionIds()).size());
        resp.setFinished(false);
        resp.setQuestion(buildQuestionView(userId, progress, questionIds, safeIndex));
        return resp;
    }

    private PracticeQuestionRespDTO buildQuestionView(
            Long userId,
            PracticeProgressDO progress,
            List<Long> questionIds,
            int index) {
        Long questionId = questionIds.get(index);
        QuestionDO question = questionMapper.selectById(questionId);
        if (question == null || question.getDelFlag() == null || question.getDelFlag() != 0) {
            throw new ClientException("题目已被删除，请重新开始刷题");
        }
        int currentIndex = progress.getCurrentIndex() == null ? 0 : progress.getCurrentIndex();
        boolean current = index == currentIndex;
        boolean markedUnknown = parseIds(progress.getUnknownQuestionIds()).contains(questionId);
        // 回看已经答过的题目（下标小于当前进度）可以看到答案；当前题只有点过「不会」才显示。
        boolean reveal = index < currentIndex || (current && markedUnknown);

        QuestionMasteryView mastery = masteryMapper
                .listByUserAndQuestions(userId, List.of(questionId))
                .stream()
                .findFirst()
                .orElse(null);

        PracticeQuestionRespDTO view = new PracticeQuestionRespDTO();
        view.setIndex(index);
        view.setQuestionId(questionId);
        view.setContent(question.getContent());
        view.setAnswer(reveal ? question.getAnswer() : null);
        view.setAnalysis(reveal ? question.getAnalysis() : null);
        view.setRevealAnswer(reveal);
        view.setCategory(question.getCategory());
        view.setTags(question.getTags());
        view.setDifficulty(question.getDifficulty());
        view.setUnknownCount(mastery == null || mastery.getUnknownCount() == null ? 0 : mastery.getUnknownCount());
        view.setMastered(mastery != null && Integer.valueOf(1).equals(mastery.getMastered()));
        view.setCurrent(current);
        return view;
    }

    private PracticeProgressDO findProgress(Long userId) {
        return progressMapper.selectOne(Wrappers.lambdaQuery(PracticeProgressDO.class)
                .eq(PracticeProgressDO::getUserId, userId));
    }

    private PracticeProgressDO requireProgress(Long userId, Long roundId) {
        if (roundId == null) {
            throw new ClientException("刷题轮次不存在");
        }
        PracticeProgressDO progress = progressMapper.selectOne(Wrappers.lambdaQuery(PracticeProgressDO.class)
                .eq(PracticeProgressDO::getId, roundId)
                .eq(PracticeProgressDO::getUserId, userId));
        if (progress == null) {
            throw new ClientException("刷题进度不存在或已结束，请重新开始");
        }
        return progress;
    }

    private String normalizeMode(String mode) {
        String value = StrUtil.trimToEmpty(mode).toUpperCase(Locale.ROOT);
        if (value.isEmpty()) {
            return MODE_SEQUENTIAL;
        }
        return switch (value) {
            case MODE_RANDOM, "随机" -> MODE_RANDOM;
            case MODE_SEQUENTIAL, "顺序" -> MODE_SEQUENTIAL;
            default -> throw new ClientException("不支持刷题模式：" + mode);
        };
    }

    private int clampIndex(Integer index, int size) {
        if (size <= 0) {
            throw new ClientException("本轮题目已失效，请重新开始刷题");
        }
        if (index == null || index < 0) {
            return 0;
        }
        return Math.min(index, size - 1);
    }

    private List<Long> parseIds(String json) {
        if (StrUtil.isBlank(json)) {
            return new ArrayList<>();
        }
        try {
            List<Long> ids = JSON.parseArray(json, Long.class);
            return ids == null ? new ArrayList<>() : new ArrayList<>(ids);
        } catch (Exception ex) {
            log.warn("刷题进度 JSON 解析失败，按空列表处理：{}", json);
            return new ArrayList<>();
        }
    }

    private String toJson(List<Long> ids) {
        return JSON.toJSONString(ids == null ? List.of() : ids);
    }
}
