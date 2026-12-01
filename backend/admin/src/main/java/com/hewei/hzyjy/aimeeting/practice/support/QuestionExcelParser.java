package com.hewei.hzyjy.aimeeting.practice.support;

import cn.hutool.core.util.StrUtil;
import com.hewei.hzyjy.aimeeting.common.convention.errorcode.BaseErrorCode;
import com.hewei.hzyjy.aimeeting.common.convention.exception.ClientException;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.QuestionImportErrorRespDTO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 个人题库的 Excel 解析器。
 *
 * <p>约定（实施计划 2.1）：一行一道题，第一行固定表头；题目、答案必填，
 * 解析、分类、标签、难度选填；空行忽略；格式或必填字段错误返回具体行号与原因。</p>
 *
 * <p>这里只负责“读 + 校验”，不写库；是否存在重复题目由业务层结合题库已有内容判断。</p>
 */
@Component
public class QuestionExcelParser {

    public static final String COL_CONTENT = "content";
    public static final String COL_ANSWER = "answer";
    public static final String COL_ANALYSIS = "analysis";
    public static final String COL_CATEGORY = "category";
    public static final String COL_TAGS = "tags";
    public static final String COL_DIFFICULTY = "difficulty";

    private static final Map<String, String> HEADER_ALIASES = new HashMap<>();

    static {
        // 一个字段支持多种常见表头写法，避免用户按自己的模板导出后无法导入。
        register(COL_CONTENT, "题目", "问题", "题干", "题目内容", "question", "content");
        register(COL_ANSWER, "答案", "参考答案", "标准答案", "answer");
        register(COL_ANALYSIS, "解析", "答案解析", "答题解析", "analysis", "explanation");
        register(COL_CATEGORY, "分类", "类别", "题目分类", "category");
        register(COL_TAGS, "标签", "关键词", "tags");
        register(COL_DIFFICULTY, "难度", "difficulty", "level");
    }

    private static void register(String field, String... aliases) {
        for (String alias : aliases) {
            HEADER_ALIASES.put(normalizeHeader(alias), field);
        }
    }

    /**
     * @param inputStream 上传的 Excel 文件流，支持 .xlsx 与 .xls
     * @param fileName    原始文件名，仅用于结果展示
     */
    public ParsedExcel parse(InputStream inputStream, String fileName) {
        String lowerName = StrUtil.blankToDefault(fileName, "").toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new ClientException("仅支持导入 .xlsx 格式的 Excel 文件");
        }
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new ClientException("Excel 中没有可用的工作表");
            }
            Sheet sheet = workbook.getSheetAt(0);
            int firstRowNum = sheet.getFirstRowNum();
            Row headerRow = firstRowNum < 0 ? null : sheet.getRow(firstRowNum);
            if (headerRow == null) {
                throw new ClientException("Excel 第一行必须是表头：题目、答案、解析、分类、标签、难度");
            }
            Map<String, Integer> columns = resolveHeader(headerRow);
            if (!columns.containsKey(COL_CONTENT) || !columns.containsKey(COL_ANSWER)) {
                throw new ClientException("Excel 表头缺少必填列：题目、答案");
            }

            DataFormatter formatter = new DataFormatter();
            List<ParsedRow> rows = new ArrayList<>();
            List<QuestionImportErrorRespDTO> errors = new ArrayList<>();

            for (int rowIndex = firstRowNum + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }
                String content = cellText(row, columns.get(COL_CONTENT), formatter);
                String answer = cellText(row, columns.get(COL_ANSWER), formatter);
                String analysis = cellText(row, columns.get(COL_ANALYSIS), formatter);
                String category = cellText(row, columns.get(COL_CATEGORY), formatter);
                String tags = cellText(row, columns.get(COL_TAGS), formatter);
                String difficulty = cellText(row, columns.get(COL_DIFFICULTY), formatter);

                if (StrUtil.isAllBlank(content, answer, analysis, category, tags, difficulty)) {
                    // 空行自动忽略，不计入总行数也不报错。
                    continue;
                }
                int rowNumber = rowIndex + 1;
                String reason = validate(content, answer, analysis, category, tags);
                if (reason != null) {
                    errors.add(new QuestionImportErrorRespDTO(rowNumber, reason));
                    continue;
                }
                rows.add(new ParsedRow(
                        rowNumber,
                        QuestionTextNormalizer.cleanText(content),
                        answer.trim(),
                        StrUtil.emptyToNull(QuestionTextNormalizer.cleanText(analysis)),
                        StrUtil.emptyToNull(category.trim()),
                        StrUtil.emptyToNull(tags.trim()),
                        normalizeDifficulty(difficulty)));
            }
            return new ParsedExcel(rows.size() + errors.size(), rows, errors);
        } catch (ClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ClientException("Excel 解析失败，请确认文件未损坏且表头正确", ex, BaseErrorCode.CLIENT_ERROR);
        }
    }

    private Map<String, Integer> resolveHeader(Row headerRow) {
        Map<String, Integer> columns = new HashMap<>();
        DataFormatter formatter = new DataFormatter();
        for (int cellIndex = headerRow.getFirstCellNum(); cellIndex < headerRow.getLastCellNum(); cellIndex++) {
            Cell cell = headerRow.getCell(cellIndex);
            String header = normalizeHeader(cell == null ? null : formatter.formatCellValue(cell));
            if (StrUtil.isBlank(header)) {
                continue;
            }
            String field = HEADER_ALIASES.get(header);
            if (field != null) {
                columns.putIfAbsent(field, cellIndex);
            }
        }
        return columns;
    }

    private String cellText(Row row, Integer columnIndex, DataFormatter formatter) {
        if (columnIndex == null) {
            return "";
        }
        Cell cell = row.getCell(columnIndex);
        return cell == null ? "" : StrUtil.nullToEmpty(formatter.formatCellValue(cell));
    }

    private String validate(String content, String answer, String analysis, String category, String tags) {
        if (StrUtil.isBlank(content)) {
            return "题目不能为空";
        }
        if (content.trim().length() > 2000) {
            return "题目长度不能超过 2000";
        }
        if (StrUtil.isBlank(answer)) {
            return "答案不能为空";
        }
        if (answer.trim().length() > 5000) {
            return "答案长度不能超过 5000";
        }
        if (analysis != null && analysis.trim().length() > 5000) {
            return "解析长度不能超过 5000";
        }
        if (category != null && category.trim().length() > 64) {
            return "分类长度不能超过 64";
        }
        if (tags != null && tags.trim().length() > 256) {
            return "标签长度不能超过 256";
        }
        return null;
    }

    /**
     * 难度统一成 EASY / MEDIUM / HARD；用户写中文也能识别，其他写法原样保留（截断到列宽）。
     */
    private String normalizeDifficulty(String raw) {
        String value = StrUtil.trimToEmpty(QuestionTextNormalizer.cleanText(raw));
        if (value.isEmpty()) {
            return null;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "简单", "容易", "低", "初级", "easy" -> "EASY";
            case "中等", "中", "中级", "medium" -> "MEDIUM";
            case "困难", "难", "高", "高级", "hard" -> "HARD";
            default -> value.length() > 16 ? value.substring(0, 16) : value;
        };
    }

    private static String normalizeHeader(String raw) {
        if (raw == null) {
            return "";
        }
        return QuestionTextNormalizer.normalizeForCompare(raw).replace(" ", "");
    }

    /**
     * 一行通过校验的题目。
     */
    public record ParsedRow(
            int rowNumber,
            String content,
            String answer,
            String analysis,
            String category,
            String tags,
            String difficulty) {
    }

    /**
     * @param totalRows 参与解析的数据行数（空行不计）
     */
    public record ParsedExcel(int totalRows, List<ParsedRow> rows, List<QuestionImportErrorRespDTO> errors) {
    }
}
