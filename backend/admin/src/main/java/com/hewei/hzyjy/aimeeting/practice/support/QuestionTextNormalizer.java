package com.hewei.hzyjy.aimeeting.practice.support;

import cn.hutool.crypto.digest.DigestUtil;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 题干文本处理：展示用文本与去重用摘要分开，避免“为了去重把用户的中文标点改成半角”。
 *
 * <p>规则固定为（实施计划第 10 节第 1 条）：
 * <ol>
 *     <li>展示文本只做空白整理：不换行空格/制表符/连续空格压缩成一个半角空格，
 *         换行统一为 \n，去掉首尾空白，保留原有全角标点；</li>
 *     <li>去重摘要在此基础上再做 NFKC（全角转半角）与忽略大小写，然后取 MD5。</li>
 * </ol>
 * 因此「Java 中　ArrayList 的区别？」与「java 中 ArrayList 的区别?」会被判定为同一道题，
 * 但列表里展示的仍然是用户原本的全角问号。</p>
 */
public final class QuestionTextNormalizer {

    private QuestionTextNormalizer() {
    }

    /**
     * 展示文本：整理空白与换行，保留标点写法。
     */
    public static String cleanText(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace("\u00A0", " ")
                .replace("\u3000", " ")
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        text = text.replaceAll("[ \\t\\x0B\\f]+", " ");
        text = text.replaceAll(" *\\n *", "\n");
        text = text.replaceAll("\\n{2,}", "\n");
        return text.trim();
    }

    /**
     * 比较文本：全角半角统一、忽略大小写，仅用于去重，不用于展示。
     */
    public static String normalizeForCompare(String raw) {
        return Normalizer.normalize(cleanText(raw), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    /**
     * 归一化题干的 MD5，写入 question.content_hash 供去重查询。
     */
    public static String hash(String raw) {
        return DigestUtil.md5Hex(normalizeForCompare(raw));
    }
}
