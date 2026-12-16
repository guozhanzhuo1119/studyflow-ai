<template>
  <div class="progress-page" v-loading="loading">
    <!-- 顶部总体统计 -->
    <el-row :gutter="16" class="summary-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value">{{ summary.total_problems }}</div>
          <div class="stat-label">题库总题数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value mint">{{ summary.attempted_problems }}</div>
          <div class="stat-label">已做过的题</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value">{{ summary.mastered_problems }}</div>
          <div class="stat-label">已掌握（正确率≥60%）</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value">{{ (summary.accuracy * 100).toFixed(0) }}%</div>
          <div class="stat-label">总正确率（{{ summary.correct_attempts }}/{{ summary.total_attempts }} 次）</div>
        </div>
      </el-col>
    </el-row>

    <!-- 按题库架构展开 -->
    <el-card class="tree-card">
      <template #header>
        <div class="header-row">
          <span class="title">学习进度（按题库架构）</span>
          <el-button size="small" @click="load">刷新</el-button>
        </div>
      </template>

      <el-collapse v-model="openSubjects">
        <el-collapse-item
          v-for="subject in subjects"
          :key="subject.id"
          :name="subject.id"
        >
          <template #title>
            <div class="node-title">
              <span class="node-name">{{ subject.name }}</span>
              <ProgressTag :done="subject.attempted_problems" :total="subject.total_problems" />
              <span class="node-meta">已掌握 {{ subject.mastered_problems }} · 正确率 {{ (subject.accuracy * 100).toFixed(0) }}%</span>
            </div>
          </template>

          <div v-for="chapter in subject.chapters" :key="chapter.id" class="chapter-block">
            <div class="chapter-head">
              <span class="chapter-name">{{ chapter.name }}</span>
              <ProgressTag :done="chapter.attempted_problems" :total="chapter.total_problems" />
              <span class="node-meta">已掌握 {{ chapter.mastered_problems }} · 正确率 {{ (chapter.accuracy * 100).toFixed(0) }}%</span>
            </div>
            <div v-for="kp in chapter.knowledge_points" :key="kp.id" class="kp-row">
              <span class="kp-name">{{ kp.name }}</span>
              <span class="kp-stat">题 {{ kp.total_problems }} · 已做 {{ kp.attempted_problems }} · 掌握 {{ kp.mastered_problems }}</span>
              <el-progress
                :percentage="kp.total_problems ? Math.round(kp.attempted_problems / kp.total_problems * 100) : 0"
                :stroke-width="8"
                :show-text="false"
                style="width: 120px"
              />
              <span class="kp-acc">正确率 {{ (kp.accuracy * 100).toFixed(0) }}%</span>
            </div>
            <div v-if="!chapter.knowledge_points.length" class="empty-node">本章暂无知识点</div>
          </div>
          <div v-if="!subject.chapters.length" class="empty-node">本科目暂无章节</div>
        </el-collapse-item>
      </el-collapse>

      <div v-if="!loading && !subjects.length" class="empty">还没有题库数据，先去题库建档吧</div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, h } from 'vue'
import { getProgress } from '../api'
import { ElMessage, ElTag } from 'element-plus'

// 轻量进度标签组件：已做 X / 共 Y
const ProgressTag = (props) =>
  h(ElTag, { size: 'small', type: props.done === props.total && props.total > 0 ? 'success' : 'info' },
    { default: () => `${props.done}/${props.total}` })

const loading = ref(false)
const summary = ref({ total_problems: 0, attempted_problems: 0, mastered_problems: 0, total_attempts: 0, correct_attempts: 0, accuracy: 0 })
const subjects = ref([])
const openSubjects = ref([])

const load = async () => {
  loading.value = true
  try {
    const res = await getProgress()
    summary.value = res.data.summary || summary.value
    subjects.value = res.data.subjects || []
    openSubjects.value = subjects.value.map((s) => s.id)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '学习进度加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.progress-page {
  height: 100%;
  overflow: auto;
  padding: 16px;
  box-sizing: border-box;
  background: transparent;
}

.summary-row { margin-bottom: 16px; }

.stat-card {
  background: var(--sf-glass);
  backdrop-filter: var(--sf-glass-blur);
  -webkit-backdrop-filter: var(--sf-glass-blur);
  border: 1px solid rgba(255, 255, 255, 0.55);
  border-radius: 12px;
  padding: 18px 20px;
  text-align: center;
  box-shadow: var(--sf-shadow);
}

.stat-value {
  font-size: 30px;
  font-weight: 700;
  color: var(--sf-text);
  line-height: 1.2;
}

.stat-value.mint { color: var(--sf-mint); }

.stat-label {
  font-size: 12px;
  color: var(--sf-text-muted);
  margin-top: 8px;
}

.tree-card {
  background: var(--sf-glass);
  backdrop-filter: var(--sf-glass-blur);
  -webkit-backdrop-filter: var(--sf-glass-blur);
  border-color: rgba(255, 255, 255, 0.55);
  color: var(--sf-text);
}

.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.title { font-weight: bold; }

.node-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.node-name { font-weight: 600; color: var(--sf-text); }

.node-meta {
  font-size: 12px;
  color: var(--sf-text-muted);
  margin-left: auto;
}

.chapter-block {
  padding: 10px 0 10px 20px;
  border-bottom: 1px dashed var(--sf-line);
}

.chapter-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.chapter-name { font-weight: 600; color: var(--sf-text-dim); }

.kp-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 5px 0 5px 24px;
  font-size: 13px;
}

.kp-name { color: var(--sf-text-dim); min-width: 120px; }
.kp-stat { color: var(--sf-text-muted); min-width: 180px; }
.kp-acc { color: var(--sf-text-muted); }

.empty-node {
  padding: 8px 0 8px 44px;
  color: var(--sf-text-muted);
  font-size: 12px;
}

.empty {
  padding: 30px;
  text-align: center;
  color: var(--sf-text-muted);
}

:deep(.el-collapse) { border: none; }
:deep(.el-collapse-item__header) {
  background: transparent;
  color: var(--sf-text);
  border-bottom: 1px solid var(--sf-line);
}
:deep(.el-collapse-item__wrap) {
  background: transparent;
  border-bottom: 1px solid var(--sf-line);
}
:deep(.el-collapse-item__content) {
  color: var(--sf-text);
  padding-bottom: 0;
}
</style>
