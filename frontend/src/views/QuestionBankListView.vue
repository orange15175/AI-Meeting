<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import AppShell from "@/components/AppShell.vue";
import { practiceApi, questionBankApi } from "@/api/questionBank";
import { formatDateTime } from "@/lib/format";
import type { PracticeSession, QuestionBankItem } from "@/types/questionBank";

const router = useRouter();

const loading = ref(false);
const banks = ref<QuestionBankItem[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(12);
const keyword = ref("");
const resume = ref<PracticeSession | null>(null);

const bankFormVisible = ref(false);
const bankFormLoading = ref(false);
const editingBankId = ref<number | null>(null);
const bankForm = reactive({ name: "", description: "", category: "" });
const bankFormTitle = computed(() => (editingBankId.value ? "编辑题库" : "新建题库"));

const startVisible = ref(false);
const startLoading = ref(false);
const startOptions = ref<QuestionBankItem[]>([]);
const startForm = reactive<{ bankIds: number[]; mode: string }>({
  bankIds: [],
  mode: "SEQUENTIAL",
});

const loadBanks = async () => {
  loading.value = true;
  try {
    const page = await questionBankApi.pageBanks({
      current: current.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
    });
    banks.value = page.records ?? [];
    total.value = page.total ?? 0;
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
};

const loadResume = async () => {
  try {
    resume.value = (await practiceApi.current()) ?? null;
  } catch {
    // 没有未完成进度时后端返回空数据，这里静默处理，不打扰列表加载。
    resume.value = null;
  }
};

onMounted(async () => {
  await Promise.all([loadBanks(), loadResume()]);
});

const search = () => {
  current.value = 1;
  loadBanks();
};

const onPageChange = (page: number) => {
  current.value = page;
  loadBanks();
};

const openBank = (bank: QuestionBankItem) => router.push(`/practice/banks/${bank.id}`);

const openCreate = () => {
  editingBankId.value = null;
  bankForm.name = "";
  bankForm.description = "";
  bankForm.category = "";
  bankFormVisible.value = true;
};

const openEdit = (bank: QuestionBankItem) => {
  editingBankId.value = bank.id;
  bankForm.name = bank.name;
  bankForm.description = bank.description ?? "";
  bankForm.category = bank.category ?? "";
  bankFormVisible.value = true;
};

const submitBankForm = async () => {
  const name = bankForm.name.trim();
  if (!name) {
    ElMessage.warning("请填写题库名称");
    return;
  }
  bankFormLoading.value = true;
  try {
    const payload = {
      name,
      description: bankForm.description.trim() || undefined,
      category: bankForm.category.trim() || undefined,
    };
    if (editingBankId.value) {
      await questionBankApi.updateBank(editingBankId.value, payload);
      ElMessage.success("题库已更新");
    } else {
      await questionBankApi.createBank(payload);
      ElMessage.success("题库已创建，可以导入题目了");
    }
    bankFormVisible.value = false;
    await loadBanks();
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    bankFormLoading.value = false;
  }
};

const removeBank = async (bank: QuestionBankItem) => {
  try {
    await ElMessageBox.confirm(
      `删除题库「${bank.name}」后，其中的题目不再出现在刷题和错题本中（历史不会次数仍保留）。`,
      "删除题库",
      { type: "warning", confirmButtonText: "删除", cancelButtonText: "取消" },
    );
  } catch {
    return;
  }
  try {
    await questionBankApi.deleteBank(bank.id);
    ElMessage.success("题库已删除");
    await Promise.all([loadBanks(), loadResume()]);
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

// 开始刷题：支持一次选多个题库，顺序 / 随机由用户决定。
const openStart = async (bankId?: number) => {
  startForm.bankIds = bankId ? [bankId] : [];
  startForm.mode = "SEQUENTIAL";
  startVisible.value = true;
  // 每次打开都重新拉取题库，避免刚新建的题库不在下拉里。
  try {
    const page = await questionBankApi.pageBanks({ current: 1, size: 100 });
    startOptions.value = page.records ?? [];
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

const confirmStart = async () => {
  if (!startForm.bankIds.length) {
    ElMessage.warning("请至少选择一个题库");
    return;
  }
  startLoading.value = true;
  try {
    await practiceApi.start({ bankIds: startForm.bankIds, mode: startForm.mode });
    startVisible.value = false;
    ElMessage.success("已开始刷题");
    router.push("/practice/room");
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    startLoading.value = false;
  }
};

const continuePractice = () => router.push("/practice/room");
</script>

<template>
  <AppShell>
    <div class="page">
      <div class="page-head">
        <div>
          <h1 class="page-title">刷题中心</h1>
          <p class="page-subtitle">维护自己的题库，按顺序或随机刷题，答案随时可查，不会次数自动累计。</p>
        </div>
        <div class="page-actions">
          <el-button @click="router.push('/practice/wrong')">错题本</el-button>
          <el-button type="primary" @click="openCreate">新建题库</el-button>
        </div>
      </div>

      <div v-if="resume" class="resume card">
        <div class="resume-main">
          <div class="resume-title">
            <el-icon><Reading /></el-icon>
            有一轮刷题没做完：第 {{ (resume.currentIndex ?? 0) + 1 }} / {{ resume.total }} 题
          </div>
          <div class="muted">
            模式：{{ resume.mode === "RANDOM" ? "随机" : "顺序" }} · 已过 {{ resume.answeredCount }} 题 ·
            不会 {{ resume.unknownCount }} 题 · 退出后进度会自动保留
          </div>
        </div>
        <el-button type="primary" @click="continuePractice">继续刷题</el-button>
      </div>

      <div class="toolbar">
        <el-input
          v-model="keyword"
          class="search"
          placeholder="搜索题库名称"
          clearable
          @keyup.enter="search"
          @clear="search"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
        <el-button @click="search">搜索</el-button>
      </div>

      <div v-loading="loading" class="grid">
        <article v-for="bank in banks" :key="bank.id" class="bank-card card">
          <header class="bank-head">
            <h3 class="bank-name" @click="openBank(bank)">{{ bank.name }}</h3>
            <el-tag v-if="bank.category" size="small" effect="plain">{{ bank.category }}</el-tag>
          </header>
          <p class="bank-desc">{{ bank.description || "暂无描述" }}</p>
          <div class="bank-stats">
            <span class="stat">
              <strong>{{ bank.questionCount }}</strong>
              <em>道题</em>
            </span>
            <span v-if="bank.wrongQuestionCount" class="stat stat-warn">
              <strong>{{ bank.wrongQuestionCount }}</strong>
              <em>道不会</em>
            </span>
          </div>
          <div class="muted bank-time">更新于 {{ formatDateTime(bank.updateTime) }}</div>
          <footer class="bank-actions">
            <el-button
              size="small"
              type="primary"
              :disabled="!bank.questionCount"
              @click="openStart(bank.id)"
            >
              开始刷题
            </el-button>
            <el-button size="small" @click="openBank(bank)">题库详情</el-button>
            <el-button size="small" text @click="openEdit(bank)">编辑</el-button>
            <el-button size="small" text type="danger" @click="removeBank(bank)">删除</el-button>
          </footer>
        </article>
      </div>

      <el-empty
        v-if="!loading && !banks.length"
        description="还没有题库，先新建一个并导入题目"
      >
        <el-button type="primary" @click="openCreate">新建题库</el-button>
      </el-empty>

      <div v-if="total > size" class="pager">
        <el-pagination
          layout="prev, pager, next, total"
          :total="total"
          :page-size="size"
          :current-page="current"
          @current-change="onPageChange"
        />
      </div>
    </div>

    <el-dialog v-model="bankFormVisible" :title="bankFormTitle" width="480px">
      <el-form label-width="72px">
        <el-form-item label="名称" required>
          <el-input v-model="bankForm.name" maxlength="64" show-word-limit placeholder="例如：Java 基础" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="bankForm.category" maxlength="64" placeholder="选填，例如：后端 / 中间件" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input
            v-model="bankForm.description"
            type="textarea"
            :rows="3"
            maxlength="512"
            show-word-limit
            placeholder="选填，简单说明这个题库的用途"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bankFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="bankFormLoading" @click="submitBankForm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="startVisible" title="开始刷题" width="520px">
      <el-form label-width="72px">
        <el-form-item label="题库" required>
          <el-select
            v-model="startForm.bankIds"
            multiple
            filterable
            placeholder="选择一个或多个题库"
            style="width: 100%"
          >
            <el-option
              v-for="bank in startOptions"
              :key="bank.id"
              :label="`${bank.name}（${bank.questionCount} 题）`"
              :value="bank.id"
              :disabled="!bank.questionCount"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="模式">
          <el-radio-group v-model="startForm.mode">
            <el-radio value="SEQUENTIAL">顺序</el-radio>
            <el-radio value="RANDOM">随机</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="同一时间只保留一轮未完成的刷题，重新开始会覆盖之前的进度。"
      />
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="startLoading" @click="confirmStart">开始</el-button>
      </template>
    </el-dialog>
  </AppShell>
</template>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
}

.page-actions {
  display: flex;
  gap: var(--space-2);
}

.resume {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-4);
  padding: var(--space-4) var(--space-6);
  border-left: 3px solid var(--color-primary);
}

.resume-title {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-weight: 600;
  margin-bottom: 2px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.search {
  max-width: 280px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: var(--space-4);
  min-height: 80px;
}

.bank-card {
  display: flex;
  flex-direction: column;
  padding: var(--space-4) var(--space-6) var(--space-4);
}

.bank-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
}

.bank-name {
  margin: 0;
  font-size: 16px;
  cursor: pointer;
}

.bank-name:hover {
  color: var(--color-primary);
}

.bank-desc {
  color: var(--color-text-secondary);
  font-size: 13px;
  margin: var(--space-2) 0 var(--space-3);
  min-height: 40px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.bank-stats {
  display: flex;
  gap: var(--space-6);
  margin-bottom: var(--space-2);
}

.stat strong {
  font-size: 20px;
  color: var(--color-primary);
  margin-right: 2px;
}

.stat em {
  font-style: normal;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.stat-warn strong {
  color: var(--color-danger);
}

.bank-time {
  margin-bottom: var(--space-3);
}

.bank-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
  border-top: 1px solid var(--color-border);
  padding-top: var(--space-3);
  margin-top: auto;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-4);
}
</style>
