<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import AppShell from "@/components/AppShell.vue";
import { practiceApi } from "@/api/questionBank";
import { formatDateTime } from "@/lib/format";
import type { WrongQuestion } from "@/types/questionBank";

const router = useRouter();

const loading = ref(false);
const starting = ref(false);
const items = ref<WrongQuestion[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(10);

const detailVisible = ref(false);
const activeQuestion = ref<WrongQuestion | null>(null);

const load = async () => {
  loading.value = true;
  try {
    const page = await practiceApi.pageWrong({ current: current.value, size: size.value });
    items.value = page.records ?? [];
    total.value = page.total ?? 0;
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
};

onMounted(load);

const onPageChange = (page: number) => {
  current.value = page;
  load();
};

const viewDetail = (row: WrongQuestion) => {
  activeQuestion.value = row;
  detailVisible.value = true;
};

const startWrong = async () => {
  if (!total.value) {
    ElMessage.warning("错题本暂时是空的");
    return;
  }
  starting.value = true;
  try {
    // 不传 questionIds 表示刷全部错题，顺序按不会次数从高到低。
    await practiceApi.startWrong({ mode: "SEQUENTIAL" });
    ElMessage.success("已按错题开始刷题");
    router.push("/practice/room");
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    starting.value = false;
  }
};

const difficultyText = (value?: string | null) => {
  const map: Record<string, string> = { EASY: "简单", MEDIUM: "中等", HARD: "困难" };
  return value ? map[value] ?? value : "—";
};
</script>

<template>
  <AppShell>
    <div class="page">
      <div class="breadcrumb muted" @click="router.push('/practice/banks')">
        <el-icon><ArrowLeft /></el-icon>
        返回我的题库
      </div>

      <div class="page-head">
        <div>
          <h1 class="page-title">错题本</h1>
          <p class="page-subtitle">
            累计点过「不会」的题目都会沉到这里，按不会次数排序，可以直接开始刷错题。
          </p>
        </div>
        <div class="page-actions">
          <el-button type="primary" :loading="starting" @click="startWrong">开始刷错题</el-button>
        </div>
      </div>

      <section class="card">
        <el-table :data="items" v-loading="loading" style="width: 100%">
          <el-table-column label="题目" min-width="320">
            <template #default="{ row }">
              <div class="question-content">{{ row.content }}</div>
            </template>
          </el-table-column>
          <el-table-column label="分类" width="120">
            <template #default="{ row }">{{ row.category || "—" }}</template>
          </el-table-column>
          <el-table-column label="难度" width="90" align="center">
            <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
          </el-table-column>
          <el-table-column label="不会次数" width="100" align="center">
            <template #default="{ row }">
              <span class="unknown-count">{{ row.unknownCount }}</span>
            </template>
          </el-table-column>
          <el-table-column label="最近不会" width="180">
            <template #default="{ row }">{{ formatDateTime(row.lastAnsweredAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="110" align="center">
            <template #default="{ row }">
              <el-button size="small" text @click="viewDetail(row)">查看答案</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-empty v-if="!loading && !items.length" description="还没有错题，刷题时点「不会」就会记录到这里" />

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
      v-model="detailVisible"
      :title="activeQuestion ? `错题详情 · 不会 ${activeQuestion.unknownCount} 次` : '错题详情'"
      width="640px"
    >
      <template v-if="activeQuestion">
        <div class="detail-label">题目</div>
        <div class="detail-text">{{ activeQuestion.content }}</div>
        <div class="detail-label">答案</div>
        <div class="detail-text">{{ activeQuestion.answer }}</div>
        <template v-if="activeQuestion.analysis">
          <div class="detail-label">解析</div>
          <div class="detail-text">{{ activeQuestion.analysis }}</div>
        </template>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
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

.detail-label {
  font-size: 13px;
  color: var(--color-text-secondary);
  margin: var(--space-3) 0 var(--space-1);
}

.detail-text {
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.8;
}
</style>
