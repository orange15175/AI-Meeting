<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import type { UploadRequestOptions } from "element-plus";
import AppShell from "@/components/AppShell.vue";
import {
  downloadQuestionTemplate,
  practiceApi,
  questionBankApi,
} from "@/api/questionBank";
import { formatDateTime } from "@/lib/format";
import type {
  ImportResult,
  QuestionBankDetail,
  QuestionItem,
} from "@/types/questionBank";

const route = useRoute();
const router = useRouter();
const bankId = Number(route.params.bankId);

const loading = ref(false);
const bank = ref<QuestionBankDetail | null>(null);
const questions = ref<QuestionItem[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(10);
const keyword = ref("");
let searchTimer: ReturnType<typeof setTimeout> | undefined;
const importing = ref(false);
const importResult = ref<ImportResult | null>(null);
const downloading = ref(false);

// 导入弹窗：先校验拿错误明细，用户点继续时用同一个 File 再提交一次。
const importDialogVisible = ref(false);
const importConfirming = ref(false);
const pendingFile = ref<File | null>(null);
const pendingResult = ref<ImportResult | null>(null);
const DIALOG_ERROR_LIMIT = 200;

const dialogResult = computed(() => pendingResult.value ?? importResult.value);
const dialogErrors = computed(() =>
  (dialogResult.value?.errors ?? []).slice(0, DIALOG_ERROR_LIMIT),
);
const hiddenErrorCount = computed(() =>
  Math.max(0, (dialogResult.value?.errors?.length ?? 0) - DIALOG_ERROR_LIMIT),
);
const canContinue = computed(
  () => Boolean(dialogResult.value?.canContinue) && (dialogResult.value?.validCount ?? 0) > 0,
);

const questionVisible = ref(false);
const questionSaving = ref(false);
const editingQuestionId = ref<number | null>(null);
const questionForm = reactive({
  content: "",
  answer: "",
  analysis: "",
  category: "",
  tags: "",
  difficulty: "",
});

const startVisible = ref(false);
const startLoading = ref(false);
const startMode = ref("SEQUENTIAL");

const difficultyText = (value?: string | null) => {
  const map: Record<string, string> = { EASY: "简单", MEDIUM: "中等", HARD: "困难" };
  return value ? map[value] ?? value : "—";
};

const difficultyType = (value?: string | null) => {
  if (value === "EASY") return "success";
  if (value === "HARD") return "danger";
  return "warning";
};

const loadBank = async () => {
  bank.value = await questionBankApi.getBank(bankId);
};

const loadQuestions = async () => {
  loading.value = true;
  try {
    const page = await questionBankApi.pageQuestions(bankId, {
      current: current.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
    });
    questions.value = page.records ?? [];
    total.value = page.total ?? 0;
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
};

// 输入时防抖搜索，回车 / 清空立即搜；搜索后回到第一页。
const onSearchInput = () => {
  if (searchTimer) {
    clearTimeout(searchTimer);
  }
  searchTimer = setTimeout(searchNow, 300);
};

const searchNow = () => {
  if (searchTimer) {
    clearTimeout(searchTimer);
  }
  current.value = 1;
  loadQuestions();
};

const refreshAll = async () => {
  try {
    await Promise.all([loadBank(), loadQuestions()]);
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

onMounted(refreshAll);

const onPageChange = (page: number) => {
  current.value = page;
  loadQuestions();
};

const handleDownloadTemplate = async () => {
  downloading.value = true;
  try {
    await downloadQuestionTemplate();
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    downloading.value = false;
  }
};

// 第一步：以校验方式提交，后端不写库；有行级错误时弹窗让用户决定继续还是取消。
const handleUpload = async (options: UploadRequestOptions) => {
  const file = options.file as File;
  importing.value = true;
  importResult.value = null;
  pendingFile.value = null;
  pendingResult.value = null;
  try {
    const result = await questionBankApi.importExcel(bankId, file, false);
    importResult.value = result;
    if (result.success) {
      ElMessage.success(result.message || "导入完成");
      current.value = 1;
      await refreshAll();
    } else if (result.errors?.length) {
      pendingFile.value = file;
      pendingResult.value = result;
      importDialogVisible.value = true;
    } else {
      ElMessage.warning(result.message || "导入失败，请检查文件");
    }
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    importing.value = false;
  }
};

// 第二步：用户确认后跳过问题行，只导入合法行。
const confirmImport = async () => {
  if (!pendingFile.value) {
    return;
  }
  importConfirming.value = true;
  try {
    const result = await questionBankApi.importExcel(bankId, pendingFile.value, true);
    importResult.value = result;
    if (!result.success) {
      ElMessage.error(result.message || "导入失败，请稍后重试");
      return;
    }
    importDialogVisible.value = false;
    pendingFile.value = null;
    pendingResult.value = null;
    ElMessage.success(result.message || "导入完成");
    current.value = 1;
    await refreshAll();
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    importConfirming.value = false;
  }
};

// 取消上传：关闭弹窗、一行都不写；保留页面上的错误卡片供用户照着改文件。
const cancelImport = () => {
  importDialogVisible.value = false;
  importConfirming.value = false;
};

const reopenImport = () => {
  if (!importResult.value?.errors?.length) {
    return;
  }
  pendingResult.value = importResult.value;
  importDialogVisible.value = true;
};

// 把列序号还原成 Excel 的列字母，方便用户直接定位到某一格。
const columnLetter = (index?: number | null) => {
  if (!index || index < 1) {
    return "";
  }
  let value = "";
  let rest = index;
  while (rest > 0) {
    const mod = (rest - 1) % 26;
    value = String.fromCharCode(65 + mod) + value;
    rest = Math.floor((rest - 1) / 26);
  }
  return value;
};

const beforeUpload = (file: File) => {
  if (!/\.(xlsx|xls)$/i.test(file.name)) {
    ElMessage.warning("请选择 .xlsx 格式的 Excel 文件");
    return false;
  }
  return true;
};

const openCreateQuestion = () => {
  editingQuestionId.value = null;
  Object.assign(questionForm, {
    content: "",
    answer: "",
    analysis: "",
    category: "",
    tags: "",
    difficulty: "",
  });
  questionVisible.value = true;
};

const openEditQuestion = (row: QuestionItem) => {
  editingQuestionId.value = row.id;
  Object.assign(questionForm, {
    content: row.content,
    answer: row.answer,
    analysis: row.analysis ?? "",
    category: row.category ?? "",
    tags: row.tags ?? "",
    difficulty: row.difficulty ?? "",
  });
  questionVisible.value = true;
};

const submitQuestion = async () => {
  if (!questionForm.content.trim()) {
    ElMessage.warning("请填写题目");
    return;
  }
  if (!questionForm.answer.trim()) {
    ElMessage.warning("请填写答案");
    return;
  }
  questionSaving.value = true;
  try {
    const payload = {
      content: questionForm.content.trim(),
      answer: questionForm.answer.trim(),
      analysis: questionForm.analysis.trim() || undefined,
      category: questionForm.category.trim() || undefined,
      tags: questionForm.tags.trim() || undefined,
      difficulty: questionForm.difficulty || undefined,
    };
    if (editingQuestionId.value) {
      await questionBankApi.updateQuestion(bankId, editingQuestionId.value, payload);
      ElMessage.success("题目已更新");
    } else {
      await questionBankApi.addQuestion(bankId, payload);
      ElMessage.success("题目已添加");
      current.value = 1;
    }
    questionVisible.value = false;
    await refreshAll();
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    questionSaving.value = false;
  }
};

const removeQuestion = async (row: QuestionItem) => {
  try {
    await ElMessageBox.confirm(
      "题目会被软删除，不再出现在刷题与错题本中，历史不会次数仍保留。",
      "删除题目",
      { type: "warning", confirmButtonText: "删除", cancelButtonText: "取消" },
    );
  } catch {
    return;
  }
  try {
    await questionBankApi.deleteQuestion(bankId, row.id);
    ElMessage.success("题目已删除");
    await refreshAll();
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

const openStart = () => {
  startMode.value = "SEQUENTIAL";
  startVisible.value = true;
};

const confirmStart = async () => {
  if (!total.value) {
    ElMessage.warning("题库还没有题目，先导入或新增题目");
    return;
  }
  startLoading.value = true;
  try {
    await practiceApi.start({ bankIds: [bankId], mode: startMode.value });
    startVisible.value = false;
    ElMessage.success("已开始刷题");
    router.push("/practice/room");
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    startLoading.value = false;
  }
};
</script>

<template>
  <AppShell>
    <div class="page" v-loading="!bank">
      <div class="breadcrumb muted" @click="router.push('/practice/banks')">
        <el-icon><ArrowLeft /></el-icon>
        返回我的题库
      </div>

      <div class="page-head">
        <div>
          <h1 class="page-title">{{ bank?.name || "题库详情" }}</h1>
          <p class="page-subtitle">
            {{ bank?.category || "未分类" }} · 共 {{ bank?.questionCount ?? total }} 道题 · 更新于
            {{ formatDateTime(bank?.updateTime) }}
          </p>
          <p v-if="bank?.description" class="bank-desc">{{ bank.description }}</p>
        </div>
        <div class="page-actions">
          <el-button @click="handleDownloadTemplate" :loading="downloading">下载模板</el-button>
          <el-button @click="openCreateQuestion">新增题目</el-button>
          <el-button type="primary" @click="openStart">开始刷题</el-button>
        </div>
      </div>

      <section class="card import-card">
        <div class="import-text">
          <h3 class="section-title">批量导入题目</h3>
          <p class="muted">
            支持 .xlsx，一行一道题，题干重复的题目会自动跳过。上传后会先校验文件，有问题的行会弹窗列出具体行列，由你决定跳过这些行继续导入还是取消。
          </p>
        </div>
        <el-upload
          class="uploader"
          drag
          :show-file-list="false"
          :http-request="handleUpload"
          :before-upload="beforeUpload"
          accept=".xlsx,.xls"
        >
          <el-icon class="upload-icon"><UploadFilled /></el-icon>
          <div class="upload-text">{{ importing ? "正在导入…" : "把 Excel 拖到这里，或点击选择文件" }}</div>
        </el-upload>
      </section>

      <el-alert
        v-if="importResult && importResult.success"
        class="import-alert"
        type="success"
        :closable="false"
        show-icon
        :title="importResult.message || `导入完成：新增 ${importResult.addedCount} 道`"
      />
      <el-alert
        v-else-if="importResult && !importResult.success"
        class="import-alert"
        type="error"
        :closable="false"
        show-icon
        :title="`有 ${importResult.failedCount} 行需要处理，尚未写入任何题目`"
      >
        <div class="error-list">
          <div v-for="item in importResult.errors.slice(0, 3)" :key="item.rowNumber">
            第 {{ item.rowNumber }} 行 · {{ item.column || "整行" }}：{{ item.reason }}
          </div>
          <div v-if="importResult.errors.length > 3" class="muted">
            还有 {{ importResult.errors.length - 3 }} 行问题…
          </div>
        </div>
        <div class="error-actions">
          <el-button size="small" @click="reopenImport">查看全部问题</el-button>
        </div>
      </el-alert>

      <section class="card">
        <div class="table-head">
          <h3 class="section-title">题目列表</h3>
          <div class="table-actions">
            <el-input
              v-model="keyword"
              class="question-search"
              clearable
              placeholder="搜索题干 / 分类 / 标签"
              @input="onSearchInput"
              @keyup.enter="searchNow"
              @clear="searchNow"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
            </el-input>
            <el-button size="small" @click="loadQuestions">刷新</el-button>
          </div>
        </div>
        <el-table :data="questions" v-loading="loading" style="width: 100%">
          <el-table-column label="题目" min-width="320">
            <template #default="{ row }">
              <div class="question-content">{{ row.content }}</div>
            </template>
          </el-table-column>
          <el-table-column label="分类" width="120">
            <template #default="{ row }">{{ row.category || "—" }}</template>
          </el-table-column>
          <el-table-column label="难度" width="90" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.difficulty" size="small" :type="difficultyType(row.difficulty)" effect="plain">
                {{ difficultyText(row.difficulty) }}
              </el-tag>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="不会次数" width="100" align="center">
            <template #default="{ row }">
              <span :class="{ 'unknown-count': row.unknownCount > 0 }">{{ row.unknownCount ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.mastered" size="small" type="success" effect="plain">已掌握</el-tag>
              <span v-else class="muted">未掌握</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" align="center">
            <template #default="{ row }">
              <el-button size="small" text @click="openEditQuestion(row)">编辑</el-button>
              <el-button size="small" text type="danger" @click="removeQuestion(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-empty
          v-if="!loading && !questions.length"
          :description="
            keyword.trim()
              ? `没有匹配「${keyword.trim()}」的题目`
              : '还没有题目，导入 Excel 或手动新增'
          "
        />

        <div v-if="total > size" class="pager">
          <el-pagination
            layout="prev, pager, next, total"
            :total="total"
            :page-size="size"
            :current-page="current"
            @current-change="onPageChange"
          />
        </div>
      </section>
    </div>

    <el-dialog
      v-model="questionVisible"
      :title="editingQuestionId ? '编辑题目' : '新增题目'"
      width="640px"
    >
      <el-form label-width="64px">
        <el-form-item label="题目" required>
          <el-input
            v-model="questionForm.content"
            type="textarea"
            :rows="3"
            maxlength="2000"
            show-word-limit
            placeholder="填写题干"
          />
        </el-form-item>
        <el-form-item label="答案" required>
          <el-input
            v-model="questionForm.answer"
            type="textarea"
            :rows="4"
            maxlength="5000"
            placeholder="填写参考答案"
          />
        </el-form-item>
        <el-form-item label="解析">
          <el-input
            v-model="questionForm.analysis"
            type="textarea"
            :rows="3"
            maxlength="5000"
            placeholder="选填，答题思路或考点"
          />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="questionForm.category" maxlength="64" placeholder="选填" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="questionForm.tags" maxlength="256" placeholder="选填，多个标签用逗号分隔" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="questionForm.difficulty" clearable placeholder="选填" style="width: 200px">
            <el-option label="简单" value="EASY" />
            <el-option label="中等" value="MEDIUM" />
            <el-option label="困难" value="HARD" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="questionVisible = false">取消</el-button>
        <el-button type="primary" :loading="questionSaving" @click="submitQuestion">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="startVisible" title="开始刷题" width="440px">
      <el-form label-width="64px">
        <el-form-item label="模式">
          <el-radio-group v-model="startMode">
            <el-radio value="SEQUENTIAL">顺序</el-radio>
            <el-radio value="RANDOM">随机</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="重新开始会覆盖当前未完成的刷题进度。"
      />
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="startLoading" @click="confirmStart">开始</el-button>
      </template>
    </el-dialog>
    <el-dialog
      v-model="importDialogVisible"
      title="文件校验未通过"
      width="760px"
      :close-on-click-modal="false"
      :close-on-press-escape="!importConfirming"
      :show-close="!importConfirming"
    >
      <div class="import-summary">
        <p class="import-file">{{ dialogResult?.fileName || "导入文件" }}</p>
        <p class="muted">
          共 {{ dialogResult?.totalRows ?? 0 }} 行数据 · 可导入
          <b>{{ dialogResult?.validCount ?? 0 }}</b> 道 · 重复
          {{ dialogResult?.duplicateCount ?? 0 }} 道 · 有问题
          <b class="danger-text">{{ dialogResult?.errors?.length ?? 0 }}</b> 行
        </p>
      </div>

      <el-alert
        v-if="!canContinue"
        class="dialog-alert"
        type="error"
        :closable="false"
        show-icon
        title="没有可以导入的题目，请按下面的提示修改 Excel 后重新上传。"
      />

      <el-table :data="dialogErrors" size="small" max-height="320" class="error-table">
        <el-table-column label="行号" width="70" align="center">
          <template #default="{ row }">
            <span class="row-no">{{ row.rowNumber }}</span>
          </template>
        </el-table-column>
        <el-table-column label="列" width="110">
          <template #default="{ row }">
            <span>{{ row.column || "—" }}</span>
            <span v-if="columnLetter(row.columnIndex)" class="col-letter">
              {{ columnLetter(row.columnIndex) }} 列
            </span>
          </template>
        </el-table-column>
        <el-table-column label="原因" min-width="180" prop="reason" />
        <el-table-column label="单元格内容" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.rawSnippet">{{ row.rawSnippet }}</span>
            <span v-else class="muted">（空）</span>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="hiddenErrorCount" class="muted more-hint">
        共 {{ dialogResult?.errors?.length ?? 0 }} 行问题，此处仅展示前 {{ DIALOG_ERROR_LIMIT }} 行。
      </p>

      <template #footer>
        <el-button :disabled="importConfirming" @click="cancelImport">取消上传</el-button>
        <el-button
          v-if="canContinue"
          type="primary"
          :loading="importConfirming"
          @click="confirmImport"
        >
          跳过 {{ dialogResult?.errors?.length ?? 0 }} 行，导入 {{ dialogResult?.validCount ?? 0 }} 道
        </el-button>
        <el-button v-else type="primary" @click="cancelImport">知道了</el-button>
      </template>
    </el-dialog>
  </AppShell>
</template>

<style scoped>
.breadcrumb {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  cursor: pointer;
  margin-bottom: var(--space-3);
}

.breadcrumb:hover {
  color: var(--color-primary);
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.page-actions {
  display: flex;
  gap: var(--space-2);
}

.bank-desc {
  color: var(--color-text-secondary);
  margin: 0;
  max-width: 720px;
}

.import-card {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.import-text {
  flex: 1;
  min-width: 260px;
}

.section-title {
  font-size: 15px;
  margin: 0 0 var(--space-2);
}

.uploader {
  width: 320px;
}

.upload-icon {
  font-size: 26px;
  color: var(--color-primary);
}

.upload-text {
  font-size: 13px;
  color: var(--color-text-secondary);
  margin-top: var(--space-1);
}

.import-alert {
  margin-bottom: var(--space-4);
}

.error-list {
  margin-top: var(--space-2);
  max-height: 180px;
  overflow: auto;
  font-size: 13px;
  line-height: 1.8;
}

.error-actions {
  margin-top: var(--space-3);
}

.danger-text {
  color: var(--color-danger);
}

.import-summary {
  margin-bottom: var(--space-2);
}

.import-summary p {
  margin: 0;
}

.import-file {
  font-weight: 500;
  margin-bottom: var(--space-1);
}

.dialog-alert {
  margin-bottom: var(--space-3);
}

.error-table {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
}

.row-no {
  font-variant-numeric: tabular-nums;
  color: var(--color-danger);
  font-weight: 500;
}

.col-letter {
  margin-left: var(--space-1);
  font-size: 12px;
  color: var(--color-text-secondary);
}

.more-hint {
  margin: var(--space-2) 0 0;
  font-size: 12px;
}

.table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-3);
  flex-wrap: wrap;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.question-search {
  width: 260px;
}

.question-content {
  white-space: pre-wrap;
  word-break: break-word;
}

.unknown-count {
  color: var(--color-danger);
  font-weight: 600;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-4);
}
</style>
