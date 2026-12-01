import { buildApiUrl, getToken, http } from "./http";
import type {
  ImportResult,
  PageResult,
  PracticePassResult,
  PracticeSession,
  PracticeUnknownResult,
  QuestionBankDetail,
  QuestionBankItem,
  QuestionItem,
  QuestionSavePayload,
  WrongQuestion,
} from "@/types/questionBank";

const BANK_BASE = "/ai-meeting/v1/question-banks";
const PRACTICE_BASE = "/ai-meeting/v1/practice";

/**
 * 个人题库接口：题库 CRUD、题目 CRUD、Excel 导入与模板下载。
 *
 * 路径与后端 QuestionBankController 一一对应；http 客户端统一补 /api 前缀和登录 token。
 */
export const questionBankApi = {
  pageBanks: (params: { current?: number; size?: number; keyword?: string }) =>
    http.get<PageResult<QuestionBankItem>>(BANK_BASE, { params }),

  createBank: (payload: { name: string; description?: string; category?: string }) =>
    http.post<QuestionBankItem>(BANK_BASE, payload),

  getBank: (bankId: number) =>
    http.get<QuestionBankDetail>(`${BANK_BASE}/${bankId}`),

  updateBank: (bankId: number, payload: { name: string; description?: string; category?: string }) =>
    http.put<void>(`${BANK_BASE}/${bankId}`, payload),

  deleteBank: (bankId: number) => http.delete<void>(`${BANK_BASE}/${bankId}`),

  // keyword 命中题干 / 分类 / 标签，留空即全量。
  pageQuestions: (bankId: number, params: { current?: number; size?: number; keyword?: string }) =>
    http.get<PageResult<QuestionItem>>(`${BANK_BASE}/${bankId}/questions`, { params }),

  addQuestion: (bankId: number, payload: QuestionSavePayload) =>
    http.post<QuestionItem>(`${BANK_BASE}/${bankId}/questions`, payload),

  updateQuestion: (bankId: number, questionId: number, payload: QuestionSavePayload) =>
    http.put<QuestionItem>(`${BANK_BASE}/${bankId}/questions/${questionId}`, payload),

  deleteQuestion: (bankId: number, questionId: number) =>
    http.delete<void>(`${BANK_BASE}/${bankId}/questions/${questionId}`),

  // 导入分两步：先以校验模式提交（skipErrorRows=false）拿逐行错误，
  // 用户确认继续时用同一个 File 带 skipErrorRows=true 再提交一次。
  importExcel: (bankId: number, file: File, skipErrorRows = false) => {
    const form = new FormData();
    form.append("file", file);
    return http.post<ImportResult>(`${BANK_BASE}/${bankId}/import`, form, {
      params: { skipErrorRows },
      timeout: 120000,
      headers: { "Content-Type": "multipart/form-data" },
    });
  },
};

/**
 * 模板下载：二进制响应不能走 Result 解包，这里用 fetch 带 token 取 blob。
 */
export const downloadQuestionTemplate = async (): Promise<void> => {
  const token = getToken();
  const response = await fetch(buildApiUrl(`${BANK_BASE}/template`), {
    headers: token ? { Authorization: `Bearer ${token}` } : undefined,
  });
  if (!response.ok) {
    throw new Error("模板下载失败，请稍后重试");
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = "个人题库导入模板.xlsx";
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
};

/**
 * 刷题接口：轮次、进度恢复、不会 / 过、错题本。
 */
export const practiceApi = {
  start: (payload: { bankIds: number[]; mode?: string }) =>
    http.post<PracticeSession>(`${PRACTICE_BASE}/sessions`, payload),

  startWrong: (payload?: { questionIds?: number[]; mode?: string }) =>
    http.post<PracticeSession>(`${PRACTICE_BASE}/sessions/from-wrong`, payload ?? {}),

  current: () => http.get<PracticeSession | null>(`${PRACTICE_BASE}/sessions/current`),

  // 回看本轮指定题目：下标小于当前进度时后端才下发答案。
  view: (roundId: number, index: number) =>
    http.get<PracticeSession>(`${PRACTICE_BASE}/sessions/${roundId}/questions/${index}`),

  markUnknown: (roundId: number) =>
    http.post<PracticeUnknownResult>(`${PRACTICE_BASE}/sessions/${roundId}/unknown`, {}),

  markPass: (roundId: number) =>
    http.post<PracticePassResult>(`${PRACTICE_BASE}/sessions/${roundId}/pass`, {}),

  pageWrong: (params: { current?: number; size?: number }) =>
    http.get<PageResult<WrongQuestion>>(`${PRACTICE_BASE}/wrong-questions`, { params }),
};
