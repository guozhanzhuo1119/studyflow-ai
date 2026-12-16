<template>
  <div>
    <!-- 统计口径：练习模式只显示四指标，正确率等模拟指标需手动解锁 -->
    <el-card style="margin-bottom: 16px">
      <template #header>
        <div class="header-row">
          <span class="title">错因统计</span>
          <el-switch
            v-model="simulateMode"
            active-text="模拟模式"
            inactive-text="练习模式"
            @change="loadStatistics"
          />
        </div>
      </template>

      <el-row :gutter="16">
        <el-col :span="14">
          <div class="section-label">错因分布（看主要矛盾）</div>
          <div v-for="item in distributionRows" :key="item.code" class="dist-row">
            <span class="dist-name">{{ item.name }}</span>
            <el-progress
              :percentage="item.percent"
              :stroke-width="14"
              :show-text="false"
              :color="item.color"
              style="flex: 1"
            />
            <span class="dist-count">{{ item.count }}</span>
          </div>
        </el-col>
        <el-col :span="10">
          <div class="metric-grid">
            <div class="metric">
              <div class="metric-value">{{ latencyText }}</div>
              <div class="metric-label">识别平均耗时（秒）</div>
              <el-alert
                v-if="stats.identify_latency_avg_sec > 30"
                title="&gt;30 秒，说明母题信号没记牢"
                type="warning"
                :closable="false"
                style="margin-top: 6px"
              />
            </div>
            <div class="metric">
              <div class="metric-value">{{ stats.decomposition_coverage || '0/0' }}</div>
              <div class="metric-label">拆解句覆盖率</div>
            </div>
            <div class="metric">
              <div class="metric-value" :class="{ danger: stats.remedy_pending_count > 3 }">
                {{ stats.remedy_pending_count }}
              </div>
              <div class="metric-label">待补错因数</div>
            </div>
            <div v-if="!practiceMode" class="metric">
              <div class="metric-value">{{ stats.accuracy == null ? '—' : stats.accuracy }}</div>
              <div class="metric-label">正确率（模拟）</div>
            </div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <el-card>
      <template #header>
        <div class="header-row">
          <span class="title">错因归因</span>
          <div>
            <el-button @click="goBack">返回</el-button>
            <el-button type="primary" :disabled="wizardActive" @click="startWizard">开始归因</el-button>
          </div>
        </div>
      </template>

      <!-- 决策树问答：跑完即弹确认框落库，不再有补录表单 -->
      <div v-if="wizardActive" class="wizard">
        <el-steps :active="stepIndex" simple style="margin-bottom: 20px">
          <el-step v-for="s in meta.decision_tree" :key="s.step" :title="`第${s.step}层`" />
        </el-steps>

        <div class="wizard-question">第{{ currentStepNo }}层 · {{ currentQuestion }}</div>
        <div class="wizard-actions">
          <el-button type="primary" size="large" @click="answer(true)">是</el-button>
          <el-button size="large" @click="answer(false)">否</el-button>
          <el-button text @click="resetWizard">重新开始</el-button>
        </div>
      </div>

      <el-empty v-else description="点击「开始归因」，按决策树定位错因，跑完即可记录" />
    </el-card>

    <!-- 归因历史 -->
    <el-card style="margin-top: 16px">
      <template #header><span class="title">归因记录</span></template>
      <el-table :data="records" stripe style="width: 100%">
        <el-table-column prop="problem_title" label="题目" min-width="160" />
        <el-table-column label="错因层" width="140">
          <template #default="scope">
            <el-tag :type="errorTagType(scope.row.error_type)">
              第{{ layerOf(scope.row.error_type) }}层 · {{ scope.row.error_type_name }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="specific_behavior" label="具体表现" min-width="200" />
        <el-table-column label="补救" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.remedy_status === '已补' ? 'success' : 'warning'">
              {{ scope.row.remedy_status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="已复盘" width="100">
          <template #default="scope">
            <el-switch
              :model-value="scope.row.reviewed"
              @change="(val) => toggleReviewed(scope.row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="scope">
            <el-button type="danger" size="small" @click="removeRecord(scope.row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getErrorMeta,
  decideErrorType,
  getErrors,
  createError,
  updateError,
  deleteError,
  getErrorStatistics,
  getProblems
} from '../api'

const route = useRoute()
const router = useRouter()

const meta = ref({ decision_tree: [], error_types: [], presets: {} })
const stats = ref({ error_distribution: {}, identify_latency_avg_sec: null, decomposition_coverage: '0/0', remedy_pending_count: 0 })
const records = ref([])
const problems = ref([])
const simulateMode = ref(false)

const wizardActive = ref(false)
const stepIndex = ref(0)
const answers = ref([])
const saving = ref(false)
const currentProblem = ref(null)

const practiceMode = computed(() => !simulateMode.value)

const currentStep = computed(() => meta.value.decision_tree[stepIndex.value] || null)
const currentQuestion = computed(() => currentStep.value ? currentStep.value.question : '')
const currentStepNo = computed(() => currentStep.value ? currentStep.value.step : stepIndex.value + 1)

const latencyText = computed(() =>
  stats.value.identify_latency_avg_sec == null ? '—' : stats.value.identify_latency_avg_sec
)

const TYPE_COLORS = {
  READ: '#f56c6c',
  IDENTIFY: '#e6a23c',
  DECOMPOSE: '#409eff',
  OPERATE: '#909399',
  BOUNDARY: '#67c23a',
  EFFICIENCY: '#8e44ad'
}

const BEHAVIOR_HINT = {
  READ: "例如：没看清问的是求 F''(1)",
  IDENTIFY: '例如：没看出要用变上限积分求导',
  DECOMPOSE: '例如：会套公式但二次求导漏了链式法则',
  OPERATE: '例如：符号算错',
  BOUNDARY: '例如：漏了 x=0 的情况',
  EFFICIENCY: '例如：方法对但步骤太绕'
}

const distributionRows = computed(() => {
  const dist = stats.value.error_distribution || {}
  const total = Object.values(dist).reduce((a, b) => a + b, 0)
  return (meta.value.error_types || []).map((t) => {
    const count = dist[t.code] || 0
    return {
      code: t.code,
      name: t.name,
      count,
      percent: total ? Math.round((count / total) * 100) : 0,
      color: TYPE_COLORS[t.code] || '#409eff'
    }
  })
})

const layerOf = (code) => {
  const idx = (meta.value.error_types || []).findIndex((t) => t.code === code)
  return idx >= 0 ? idx + 1 : '?'
}

const codeName = (code) => {
  const found = (meta.value.error_types || []).find((t) => t.code === code)
  return found ? found.name : code
}

onMounted(async () => {
  await loadMeta()
  await loadProblems()
  await loadStatistics()
  await loadRecords()

  const problemId = route.query.problem_id
  if (problemId) {
    const target = problems.value.find((p) => p.id === problemId)
    if (target) {
      currentProblem.value = target
      startWizard()
    }
  }
})

const loadMeta = async () => {
  try {
    const res = await getErrorMeta()
    meta.value = res.data
  } catch (error) {
    ElMessage.error('加载错因元数据失败')
  }
}

const loadProblems = async () => {
  try {
    const res = await getProblems()
    problems.value = res.data
  } catch (error) {
    problems.value = []
  }
}

const loadStatistics = async () => {
  try {
    const res = await getErrorStatistics(practiceMode.value)
    stats.value = res.data
  } catch (error) {
    ElMessage.error('加载统计失败')
  }
}

const loadRecords = async () => {
  try {
    const res = await getErrors()
    records.value = res.data
  } catch (error) {
    ElMessage.error('加载归因记录失败')
  }
}

const startWizard = async () => {
  if (!currentProblem.value) {
    const picked = await pickProblem()
    if (!picked) return
    currentProblem.value = picked
  }
  resetWizard()
  wizardActive.value = true
}

const pickProblem = () => {
  return new Promise((resolve) => {
    if (!problems.value.length) {
      ElMessage.warning('题库为空，请先添加题目')
      resolve(null)
      return
    }
    ElMessageBox.prompt('输入题目 ID（可从题目列表复制，或输入标题关键字）', '选择要归因的题目', {
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
      .then(({ value }) => {
        const target = problems.value.find(
          (p) => p.id === value || p.title.includes(value)
        )
        if (!target) {
          ElMessage.error('没找到这道题')
          resolve(null)
          return
        }
        resolve(target)
      })
      .catch(() => resolve(null))
  })
}

const answer = async (yes) => {
  const step = currentStep.value
  if (!step) return
  answers.value.push(yes)

  const hit = yes === step.match_answer
  const atEnd = !hit && step.next_step == null

  if (!hit && !atEnd) {
    stepIndex.value = meta.value.decision_tree.findIndex((s) => s.step === step.next_step)
    return
  }

  // 命中或走到末端：判定错因，弹确认框落库（末端由后端兜底给结论，不再白跑）
  try {
    const res = await decideErrorType(answers.value, '')
    const code = res.data.error_type
    await confirmAndSave(code, codeName(code), layerOf(code))
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error('决策树判定失败')
      resetWizard()
    }
  }
}

const confirmAndSave = async (code, name, level) => {
  let behavior = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `这道题的问题出在第 ${level} 层：<b>${name}</b><br/><span style="color:#909399;font-size:12px">写一句话记下具体表现（可选，≤50字），不写就用错因名</span>`,
      '确认归因记录',
      {
        dangerouslyUseHTMLString: true,
        confirmButtonText: '确认记录',
        cancelButtonText: '取消',
        inputPlaceholder: BEHAVIOR_HINT[code] || '一句话说清错在哪',
        inputValidator: (v) => (!v || v.length <= 50) ? true : '最多 50 个字'
      }
    )
    behavior = (value || '').trim()
  } catch (error) {
    resetWizard()
    return
  }

  saving.value = true
  try {
    await createError({
      problem_id: currentProblem.value.id,
      problem_title: currentProblem.value.title,
      topic: currentProblem.value.tags || null,
      error_type: code,
      specific_behavior: behavior || name,
      remedy_status: '待补',
      reviewed: false
    })
    ElMessage.success(`已记录：第 ${level} 层 · ${name}`)
    resetWizard()
    await loadStatistics()
    await loadRecords()
  } catch (error) {
    const detail = error.response?.data?.detail
    ElMessage.error(typeof detail === 'string' ? detail : '保存失败，请重试')
  } finally {
    saving.value = false
  }
}

const resetWizard = () => {
  wizardActive.value = false
  stepIndex.value = 0
  answers.value = []
  currentProblem.value = null
}

const toggleReviewed = async (row, val) => {
  try {
    await updateError(row.id, { reviewed: val })
    row.reviewed = val
  } catch (error) {
    ElMessage.error('更新失败')
  }
}

const removeRecord = async (id) => {
  try {
    await deleteError(id)
    ElMessage.success('已删除')
    await loadStatistics()
    await loadRecords()
  } catch (error) {
    ElMessage.error('删除失败')
  }
}

const errorTagType = (code) => {
  const map = {
    READ: 'danger',
    IDENTIFY: 'warning',
    DECOMPOSE: 'primary',
    OPERATE: 'info',
    BOUNDARY: 'success',
    EFFICIENCY: 'info'
  }
  return map[code] || 'info'
}

const goBack = () => router.back()
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title {
  font-size: 18px;
  font-weight: bold;
}
.section-label {
  font-size: 13px;
  color: #909399;
  margin-bottom: 10px;
}
.dist-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.dist-name {
  width: 70px;
  font-size: 13px;
  color: #606266;
}
.dist-count {
  width: 30px;
  text-align: right;
  font-weight: bold;
}
.metric-grid {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.metric-value {
  font-size: 22px;
  font-weight: bold;
  color: #303133;
}
.metric-value.danger {
  color: #f56c6c;
}
.metric-label {
  font-size: 12px;
  color: #909399;
}
.wizard-question {
  font-size: 18px;
  font-weight: bold;
  margin: 24px 0;
  color: #303133;
}
.wizard-actions {
  display: flex;
  gap: 12px;
}
</style>
