/**
 * 刷题中心数据类型。
 *
 * 与后端 practice 模块的 DTO 一一对应：题库、题目、Excel 导入结果、刷题轮次与错题本。
 */

export interface PageResult<T> {
  records: T[];
  total: number;
  current?: number;
  size?: number;
}

export interface QuestionBankItem {
  id: number;
  name: string;
  description?: string | null;
  category?: string | null;
  questionCount: number;
  wrongQuestionCount: number;
  createTime?: string | null;
  updateTime?: string | null;
}

export interface QuestionBankDetail {
  id: number;
  name: string;
  description?: string | null;
  category?: string | null;
  questionCount: number;
  createTime?: string | null;
  updateTime?: string | null;
}

export interface QuestionItem {
  id: number;
  content: string;
  answer: string;
  analysis?: string | null;
  category?: string | null;
  tags?: string | null;
  difficulty?: string | null;
  sortOrder?: number | null;
  unknownCount?: number;
  mastered?: boolean;
  createTime?: string | null;
  updateTime?: string | null;
}

export interface QuestionSavePayload {
  content: string;
  answer: string;
  analysis?: string;
  category?: string;
  tags?: string;
  difficulty?: string;
}

export interface ImportRowError {
  rowNumber: number;
  /** 出错的中文列名（题目 / 答案 / 解析 / 分类 / 标签） */
  column?: string | null;
  /** Excel 中的列序号，从 1 开始 */
  columnIndex?: number | null;
  reason: string;
  /** 出错单元格原文，为空表示该格没填 */
  rawSnippet?: string | null;
}

export interface ImportResult {
  fileName: string;
  totalRows: number;
  addedCount: number;
  duplicateCount: number;
  failedCount: number;
  /** 被跳过的行数，校验模式下为 0 */
  skippedCount?: number;
  /** 校验通过、可以入库的行数 */
  validCount?: number;
  /** 错误是否属于可以跳过继续导入的行级问题 */
  canContinue?: boolean;
  success: boolean;
  message?: string | null;
  errors: ImportRowError[];
}

export interface PracticeQuestion {
  index: number;
  questionId: number;
  content: string;
  answer?: string | null;
  analysis?: string | null;
  revealAnswer: boolean;
  category?: string | null;
  tags?: string | null;
  difficulty?: string | null;
  /** 跨轮次累计的不会次数 */
  unknownCount: number;
  mastered: boolean;
  /** 是否为本轮当前待作答的题目 */
  current: boolean;
}

export interface PracticeSession {
  roundId: number;
  mode: string;
  source: string;
  currentIndex: number;
  total: number;
  answeredCount: number;
  unknownCount: number;
  finished: boolean;
  question?: PracticeQuestion | null;
}

export interface PracticeUnknownResult {
  roundId: number;
  questionId: number;
  unknownCount: number;
  roundUnknownCount: number;
  alreadyMarked: boolean;
  answer?: string | null;
  analysis?: string | null;
}

export interface PracticePassResult {
  passedQuestionId: number;
  finished: boolean;
  session?: PracticeSession | null;
}

export interface WrongQuestion {
  questionId: number;
  content: string;
  answer: string;
  analysis?: string | null;
  category?: string | null;
  tags?: string | null;
  difficulty?: string | null;
  unknownCount: number;
  mastered: boolean;
  lastAnsweredAt?: string | null;
}
