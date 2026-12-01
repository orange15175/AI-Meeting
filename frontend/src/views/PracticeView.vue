<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import AppShell from "@/components/AppShell.vue";
import { practiceApi } from "@/api/questionBank";
import type { PracticeSession } from "@/types/questionBank";

const router = useRouter();

const loading = ref(true);
const session = ref<PracticeSession | null>(null);
const viewIndex = ref(0);
const markingUnknown = ref(false);
const passing = ref(false);
const finishedSummary = ref<{ total: number; unknown: number } | null>(null);

const question = computed(() => session.value?.question ?? null);
const isCurrent = computed(() => !!question.value?.current);
const revealed = computed(() => !!question.value?.revealAnswer);
const progressPercent = computed(() => {
  if (!session.value || !session.value.total) return 0;
  return Math.round((viewIndex.value / session.value.total) * 100);
});

const applySession = (next: PracticeSession | null) => {
  session.value = next;
  viewIndex.value = next?.question?.index ?? next?.currentIndex ?? 0;
};

const loadCurrent = async () => {
  loading.value = true;
  finishedSummary.value = null;
  try {
    const data = await practiceApi.current();
    applySession(data ?? null);
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
};

onMounted(loadCurrent);

const goPrev = async () => {
  if (!session.value || viewIndex.value <= 0) return;
  try {
    const data = await practiceApi.view(session.value.roundId, viewIndex.value - 1);
    applySession(data);
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

const backToCurrent = async () => {
  if (!session.value) return;
  try {
    const data = await practiceApi.view(session.value.roundId, session.value.currentIndex);
    applySession(data);
  } catch (error) {
    ElMessage.error((error as Error).message);
  }
};

// 「不会并查看答案」：同一轮同一题只累计一次，后端用幂等控制，这里重复点击也安全。
const markUnknown = async () => {
  if (!session.value || !question.value) return;
  markingUnknown.value = true;
  try {
    const result = await practiceApi.markUnknown(session.value.roundId);
    session.value = {
      ...session.value,
      unknownCount: result.roundUnknownCount,
      question: {
        ...question.value,
        revealAnswer: true,
        answer: result.answer,
        analysis: result.analysis,
        unknownCount: result.unknownCount,
      },
    };
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    markingUnknown.value = false;
  }
};

// 「过」：表示已掌握并进入下一题；最后一题过后本轮结束。
const markPass = async () => {
  if (!session.value || !question.value) return;
  const summary = {
    total: session.value.total,
    unknown: session.value.unknownCount,
  };
  passing.value = true;
  try {
    const result = await practiceApi.markPass(session.value.roundId);
    if (result.finished || !result.session) {
      session.value = null;
      finishedSummary.value = { ...summary, unknown: result.session?.unknownCount ?? summary.unknown };
      return;
    }
    applySession(result.session);
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    passing.value = false;
  }
};

const exitToBanks = () => router.push("/practice/banks");
const goWrongBook = () => router.push("/practice/wrong");
</script>

<template>
  <AppShell>
    <div class="page practice-page" v-loading="loading">
      <template v-if="session">
        <div class="practice-head">
          <div>
            <div class="practice-title">
              <span>刷题中</span>
              <el-tag size="small" effect="plain">{{ session.mode === "RANDOM" ? "随机模式" : "顺序模式" }}</el-tag>
              <el-tag v-if="session.source === 'WRONG'" size="small" type="danger" effect="plain">错题刷题</el-tag>
            </div>
            <div class="muted">
              第 {{ viewIndex + 1 }} / {{ session.total }} 题 · 已过 {{ session.answeredCount }} 题 ·
              本轮不会 {{ session.unknownCount }} 题
            </div>
          </div>
          <div class="head-actions">
            <el-button @click="exitToBanks">退出</el-button>
          </div>
        </div>

        <el-progress :percentage="progressPercent" :show-text="false" class="progress" />

        <section v-if="question" class="card question-card">
          <div class="question-meta">
            <span class="question-index">第 {{ question.index + 1 }} 题</span>
            <el-tag v-if="question.category" size="small" effect="plain">{{ question.category }}</el-tag>
            <el-tag
              v-if="question.difficulty"
              size="small"
              type="warning"
              effect="plain"
            >
              {{ question.difficulty === "EASY" ? "简单" : question.difficulty === "HARD" ? "困难" : "中等" }}
            </el-tag>
            <span v-if="question.unknownCount > 0" class="history-unknown">
              历史不会 {{ question.unknownCount }} 次
            </span>
          </div>

          <div class="question-text">{{ question.content }}</div>

          <div v-if="revealed" class="answer-block">
            <div class="answer-section">
              <h4>答案</h4>
              <div class="answer-text">{{ question.answer || "（该题没有填写答案）" }}</div>
            </div>
            <div v-if="question.analysis" class="answer-section">
              <h4>解析</h4>
              <div class="answer-text">{{ question.analysis }}</div>
            </div>
          </div>

          <div class="question-actions">
            <div class="left-actions">
              <el-button :disabled="viewIndex <= 0" @click="goPrev">
                <el-icon><ArrowLeft /></el-icon>
                上一题
              </el-button>
            </div>

            <div class="right-actions">
              <template v-if="!isCurrent">
                <span class="muted view-tip">正在回看已答过的题目</span>
                <el-button @click="backToCurrent">回到当前题</el-button>
              </template>
              <template v-else>
                <el-button
                  v-if="!revealed"
                  :loading="markingUnknown"
                  @click="markUnknown"
                >
                  不会，查看答案
                </el-button>
                <el-button type="primary" :loading="passing" @click="markPass">
                  {{ revealed ? "过，下一题" : "过" }}
                </el-button>
              </template>
            </div>
          </div>
        </section>
      </template>

      <template v-else-if="!loading">
        <section v-if="finishedSummary" class="card finish-card">
          <h2 class="finish-title">本轮刷题完成</h2>
          <p class="page-subtitle">
            共 {{ finishedSummary.total }} 题，本轮标记「不会」{{ finishedSummary.unknown }} 题。
          </p>
          <div class="finish-actions">
            <el-button type="primary" @click="exitToBanks">返回我的题库</el-button>
            <el-button @click="goWrongBook">去错题本复习</el-button>
          </div>
        </section>

        <el-empty v-else description="当前没有未完成的刷题">
          <el-button type="primary" @click="exitToBanks">去我的题库</el-button>
          <el-button @click="goWrongBook">打开错题本</el-button>
        </el-empty>
      </template>
    </div>
  </AppShell>
</template>

<style scoped>
.practice-page {
  max-width: 960px;
}

.practice-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-3);
}

.practice-title {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 2px;
}

.head-actions {
  display: flex;
  gap: var(--space-2);
}

.progress {
  margin-bottom: var(--space-4);
}

.question-card {
  padding: var(--space-6);
}

.question-meta {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.question-index {
  font-weight: 600;
  color: var(--color-primary);
}

.history-unknown {
  font-size: 12px;
  color: var(--color-danger);
  background: rgba(220, 38, 38, 0.08);
  border-radius: 999px;
  padding: 2px 10px;
}

.question-text {
  font-size: 17px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
  padding: var(--space-4) 0;
  border-top: 1px dashed var(--color-border);
  border-bottom: 1px dashed var(--color-border);
}

.answer-block {
  margin-top: var(--space-4);
  background: var(--color-bg);
  border-radius: var(--radius-sm);
  padding: var(--space-4) var(--space-6);
}

.answer-section + .answer-section {
  margin-top: var(--space-4);
}

.answer-section h4 {
  margin: 0 0 var(--space-2);
  font-size: 13px;
  color: var(--color-text-secondary);
  font-weight: 600;
}

.answer-text {
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.8;
}

.question-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-top: var(--space-6);
  flex-wrap: wrap;
}

.right-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.view-tip {
  font-size: 13px;
}

.finish-card {
  text-align: center;
  padding: var(--space-12) var(--space-6);
}

.finish-title {
  font-size: 22px;
  margin: 0 0 var(--space-2);
}

.finish-actions {
  display: flex;
  justify-content: center;
  gap: var(--space-3);
  margin-top: var(--space-4);
}
</style>
