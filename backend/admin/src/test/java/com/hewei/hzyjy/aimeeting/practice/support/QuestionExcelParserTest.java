package com.hewei.hzyjy.aimeeting.practice.support;

import com.hewei.hzyjy.aimeeting.common.convention.exception.ClientException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Excel 导入解析与去重规则的单元测试。
 *
 * <p>同时验证 POI 在当前 JDK 下读写 .xlsx 可用，避免导入功能上线才发现运行时不兼容。</p>
 */
class QuestionExcelParserTest {

    private final QuestionExcelParser parser = new QuestionExcelParser();

    @Test
    void parseShouldReadHeaderAliasesAndSkipBlankRows() throws IOException {
        byte[] content = workbook(sheet -> {
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("题干");
            header.createCell(1).setCellValue("参考答案");
            header.createCell(2).setCellValue("解析");
            header.createCell(3).setCellValue("分类");
            header.createCell(4).setCellValue("标签");
            header.createCell(5).setCellValue("难度");

            Row first = sheet.createRow(1);
            first.createCell(0).setCellValue("ArrayList 和 LinkedList 的区别？");
            first.createCell(1).setCellValue("数组 vs 链表");
            first.createCell(2).setCellValue("从时间复杂度回答");
            first.createCell(3).setCellValue("Java 集合");
            first.createCell(4).setCellValue("集合,基础");
            first.createCell(5).setCellValue("简单");

            // 第 3 行为空行，应被忽略
            sheet.createRow(2);

            Row second = sheet.createRow(3);
            second.createCell(0).setCellValue("Spring 事务何时失效？");
            second.createCell(1).setCellValue("自调用不生效");
        });

        QuestionExcelParser.ParsedExcel parsed = parser.parse(
                new ByteArrayInputStream(content), "题目.xlsx");

        assertEquals(2, parsed.totalRows());
        assertTrue(parsed.errors().isEmpty());
        assertEquals("EASY", parsed.rows().get(0).difficulty());
        assertEquals(2, parsed.rows().get(0).rowNumber());
        assertEquals("ArrayList 和 LinkedList 的区别？", parsed.rows().get(0).content());
        assertNull(parsed.rows().get(1).difficulty());
        assertEquals(4, parsed.rows().get(1).rowNumber());
    }

    @Test
    void parseShouldReportRowNumberForMissingRequiredFields() throws IOException {
        byte[] content = workbook(sheet -> {
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("题目");
            header.createCell(1).setCellValue("答案");

            Row first = sheet.createRow(1);
            first.createCell(0).setCellValue("有题无答案");
            first.createCell(1).setCellValue("   ");

            Row second = sheet.createRow(2);
            second.createCell(0).setCellValue("正常题目");
            second.createCell(1).setCellValue("正常答案");
        });

        QuestionExcelParser.ParsedExcel parsed = parser.parse(
                new ByteArrayInputStream(content), "题目.xlsx");

        assertEquals(2, parsed.totalRows());
        assertEquals(1, parsed.errors().size());
        assertEquals(2, parsed.errors().get(0).getRowNumber());
        assertEquals("答案不能为空", parsed.errors().get(0).getReason());
        assertEquals(1, parsed.rows().size());
    }

    @Test
    void parseShouldRejectFileWithoutRequiredHeaders() throws IOException {
        byte[] content = workbook(sheet -> {
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("题目");
        });

        ClientException exception = assertThrows(ClientException.class,
                () -> parser.parse(new ByteArrayInputStream(content), "题目.xlsx"));
        assertTrue(exception.getMessage().contains("表头"));
    }

    @Test
    void parseShouldRejectNonExcelExtension() {
        assertThrows(ClientException.class,
                () -> parser.parse(new ByteArrayInputStream(new byte[0]), "题目.csv"));
    }

    /**
     * 归一化规则直接决定去重结果：全角半角、空白、大小写差异都应视为同一道题。
     */
    @Test
    void normalizeShouldUnifyWidthWhitespaceAndCase() {
        String first = "  Java  中　ArrayList 和 LinkedList 的区别？ ";
        String second = "java 中 ArrayList 和 LinkedList 的区别？";

        assertEquals(QuestionTextNormalizer.hash(first), QuestionTextNormalizer.hash(second));
        assertFalse(QuestionTextNormalizer.hash(first).isEmpty());
        assertEquals(32, QuestionTextNormalizer.hash(first).length());
    }

    private byte[] workbook(java.util.function.Consumer<Sheet> customizer) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("题目");
            customizer.accept(sheet);
            workbook.write(outputStream);
            return outputStream.toByteArray();
        }
    }
}
