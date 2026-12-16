<template>
  <div class="quiz-page">
    <!-- 顶部专注条 -->
    <header class="quiz-top">
      <button class="back-btn" @click="goBack">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M19 12H6M11 6l-6 6 6 6"/></svg>
        返回题库
      </button>
      <div class="top-mid">
        <span class="q-pos">第 {{ currentNo }} 题 <i>/</i> 共 {{ total }} 题</span>
        <div class="seg-progress">
          <span
            v-for="(q, i) in questions"
            :key="q.id"
            class="seg"
            :class="{ done: i < index, cur: i === index, ok: results[i] === 'correct', bad: results[i] === 'wrong' }"
          ></span>
        </div>
      </div>
      <span class="timer">{{ timerText }}</span>
    </header>

    <!-- 题卡：统一显示原题（文字 / 图片 / 公式），不再区分题型 -->
    <main class="quiz-body" v-if="current">
      <article class="quiz-card" :key="current.id">
        <div class="q-head">
          <span class="q-no">{{ pad(index + 1) }}</span>
          <span class="tag">{{ diffLabel(current.difficulty) }}</span>
          <span class="tag plain" v-if="current.kp_name">{{ current.kp_name }}</span>
        </div>

        <h2 class="q-stem">{{ current.title }}</h2>
        <div class="q-content" v-if="current.content">
          <MarkdownViewer :source="current.content" />
        </div>

        <!-- 自评：做完对答案，自己标记做对/做错 -->
        <div class="self-grade" v-if="!result">
          <p class="key-tip">在纸上做完后，自己标记结果</p>
          <div class="grade-actions">
            <el-button size="large" @click="record('wrong')" :loading="submitting">
              做错了，记入错题本
            </el-button>
            <el-button size="large" type="primary" @click="record('correct')" :loading="submitting">
              做对了
            </el-button>
          </div>
        </div>

        <!-- 记录后展开解析 -->
        <div class="result-panel" v-else>
          <div class="result-title" :class="result.result">
            {{ result.result === 'correct' ? '已记录：做对' : '已记录：做错，已加入错题本' }}
          </div>
          <div v-if="current.explanation" class="explain-text">
            <strong>解析：</strong>
            <MarkdownViewer :source="current.explanation" />
          </div>
          <div class="quiz-actions">
            <el-button type="primary" size="large" @click="next">
              {{ index === total - 1 ? '完成练习' : '下一题' }}
            </el-button>
          </div>
        </div>
      </article>
    </main>

    <main class="quiz-body" v-else>
      <div class="quiz-card empty">
        <p v-if="loading">正在加载题目…</p>
        <template v-else>
          <p>本章还没有题目，先去题库添加吧</p>
          <el-button type="primary" @click="goBack">返回题库</el-button>
        </template>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getKnowledgePoints, getProblems, createAttempt } from '../api'
import { ElMessage } from 'element-plus'
import MarkdownViewer from '../components/MarkdownViewer.vue'

const route = useRoute()
const router = useRouter()

const questions = ref([])
const index = ref(0)
const result = ref(null)
const submitting = ref(false)
const loading = ref(true)

// 专注计时
const seconds = ref(0)
let timer = null
const timerText = computed(() => {
  const m = String(Math.floor(seconds.value / 60)).padStart(2, '0')
  const s = String(seconds.value % 60).padStart(2, '0')
  return `本次练习 ${m}:${s}`
})

const pad = (n) => String(n).padStart(2, '0')
const total = computed(() => questions.value.length)
const current = computed(() => questions.value[index.value] || null)
const currentNo = computed(() => (total.value ? index.value + 1 : 0))
const results = ref([])

const diffLabel = (d) => {
  const n = Number(d)
  if (!n) return '练习'
  if (n <= 2) return '入门'
  if (n === 3) return '进阶'
  return '挑战'
}

// 自评记录：直接把 correct / wrong 写入 attempt，错题本和学习记录照常更新
const record = async (value) => {
  if (submitting.value || !current.value) return
  submitting.value = true
  try {
    const res = await createAttempt({
      target_type: 'problem',
      target_id: current.value.id,
      result: value,
      source: 'manual'
    })
    result.value = res.data
    results.value[index.value] = res.data.result
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '记录失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

const next = () => {
  if (index.value < total.value - 1) {
    index.value += 1
    result.value = null
  } else {
    goBack(true)
  }
}

const goBack = (finished = false) => {
  if (finished) ElMessage.success('练习完成，已同步作答记录')
  router.push('/')
}

const onKey = (e) => {
  if (route.path !== '/quiz') return
  if (e.key === 'Enter') {
    if (result.value) next()
    else if (!submitting.value) record('correct')
  }
}

onMounted(async () => {
  window.addEventListener('keydown', onKey)
  timer = setInterval(() => { seconds.value += 1 }, 1000)
  try {
    // 章节名（面包屑备用）+ 章节下全部知识点 -> 题目（不再按题型过滤）
    const chapterId = route.query.chapter_id
    const kpRes = await getKnowledgePoints(chapterId)
    const kps = kpRes.data || []
    const list = []
    for (const kp of kps) {
      const pRes = await getProblems(kp.id)
      for (const p of pRes.data || []) {
        list.push({ ...p, kp_name: kp.name })
      }
    }
    questions.value = list
    results.value = new Array(list.length).fill(null)
    // 指定了起始题则从该题开始
    const startId = route.query.problem_id
    if (startId) {
      const i = list.findIndex((p) => String(p.id) === String(startId))
      if (i > 0) index.value = i
    }
  } catch (error) {
    ElMessage.error('加载题目失败')
  } finally {
    loading.value = false
  }
})

onUnmounted(() => {
  window.removeEventListener('keydown', onKey)
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.quiz-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(ellipse 90% 55% at 50% -8%, rgba(124, 92, 196, 0.05), transparent 60%),
    repeating-linear-gradient(0deg, rgba(124, 92, 196, 0.03) 0 1px, transparent 1px 44px),
    repeating-linear-gradient(90deg, rgba(124, 92, 196, 0.03) 0 1px, transparent 1px 44px),
    rgba(236, 231, 244, 0.74);
}

/* ---------- 顶部专注条 ---------- */
.quiz-top {
  flex: none;
  height: 54px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
  border-bottom: 1px solid var(--sf-line);
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(12px);
}

.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 14px;
  border-radius: 9px;
  border: 1px solid var(--sf-line);
  background: transparent;
  color: var(--sf-text-dim);
  font-size: 13px;
  cursor: pointer;
  transition: 0.16s;
}

.back-btn:hover {
  border-color: var(--sf-mint-line);
  color: var(--sf-mint);
}

.top-mid {
  display: flex;
  align-items: center;
  gap: 16px;
}

.q-pos {
  font-size: 13.5px;
  color: var(--sf-text);
}

.q-pos i { color: var(--sf-text-muted); font-style: normal; }

.seg-progress {
  display: flex;
  gap: 5px;
}

.seg {
  width: 26px;
  height: 5px;
  border-radius: 99px;
  background: rgba(124, 92, 196, 0.12);
}

.seg.cur { background: var(--sf-mint); box-shadow: 0 0 8px rgba(124, 92, 196, 0.5); }
.seg.ok { background: rgba(124, 92, 196, 0.55); }
.seg.bad { background: rgba(240, 106, 106, 0.55); }

.timer {
  font-size: 12.5px;
  color: var(--sf-text-muted);
  font-variant-numeric: tabular-nums;
}

/* ---------- 题卡 ---------- */
.quiz-body {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  overflow: auto;
}

.quiz-card {
  width: 720px;
  max-width: 100%;
  background: var(--sf-panel);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border: 1px solid var(--sf-mint-line);
  border-radius: 16px;
  box-shadow: 0 20px 50px rgba(90, 68, 150, 0.18), var(--sf-mint-glow);
  padding: 26px 30px;
}

.quiz-card.empty {
  text-align: center;
  color: var(--sf-text-muted);
}

.q-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
}

.q-no {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-weight: 700;
  color: var(--sf-mint);
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
}

.tag {
  font-size: 11.5px;
  padding: 2px 10px;
  border-radius: 6px;
  color: var(--sf-mint);
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
}

.tag.plain {
  color: var(--sf-text-muted);
  background: rgba(124, 92, 196, 0.05);
  border-color: var(--sf-line);
}

.q-stem {
  margin: 0 0 6px;
  font-size: 17px;
  line-height: 1.7;
  color: var(--sf-text);
}

.q-content { margin-bottom: 8px; color: var(--sf-text-dim); font-size: 14px; }

/* MarkdownViewer 默认是浅色主题的黑字，在暗色题卡上要覆盖成亮字 */
.q-content :deep(.md-viewer),
.explain-text :deep(.md-viewer) {
  color: var(--sf-text-dim);
}
.q-content :deep(.md-viewer code),
.explain-text :deep(.md-viewer code) {
  background: rgba(124, 92, 196, 0.09);
  color: var(--sf-text);
}
.q-content :deep(.md-viewer pre),
.explain-text :deep(.md-viewer pre) {
  background: rgba(124, 92, 196, 0.07);
}
.q-content :deep(.md-viewer pre code),
.explain-text :deep(.md-viewer pre code) {
  background: transparent;
}
.q-content :deep(.md-viewer blockquote),
.explain-text :deep(.md-viewer blockquote) {
  color: var(--sf-text-muted);
  border-left-color: var(--sf-mint-line);
}
.q-content :deep(.md-viewer th),
.q-content :deep(.md-viewer td),
.explain-text :deep(.md-viewer th),
.explain-text :deep(.md-viewer td) {
  border-color: var(--sf-line);
}

/* ---------- 自评 ---------- */
.self-grade {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px dashed var(--sf-line);
}

.grade-actions {
  display: flex;
  gap: 12px;
  margin-top: 12px;
}

.key-tip {
  margin: 0;
  font-size: 12px;
  color: var(--sf-text-muted);
}

/* ---------- 记录结果与解析 ---------- */
.result-panel {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px dashed var(--sf-line);
}

.result-title {
  font-weight: 600;
  font-size: 14px;
  margin-bottom: 10px;
}

.result-title.correct { color: var(--sf-mint); }
.result-title.wrong { color: #F06A6A; }

.explain-text {
  font-size: 13.5px;
  color: var(--sf-text-dim);
  line-height: 1.8;
}

.quiz-actions {
  margin-top: 22px;
  display: flex;
  align-items: center;
  justify-content: flex-end;
}
</style>
