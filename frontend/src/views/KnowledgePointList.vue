<template>
  <div>
    <el-card>
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span style="font-size: 18px; font-weight: bold">
            {{ pathText }} · 知识点列表
          </span>
          <div>
            <el-button @click="goBack">返回章节</el-button>
            <el-button type="primary" @click="openAdd">新建知识点</el-button>
          </div>
        </div>
      </template>

      <div v-loading="loading">
        <el-empty v-if="!groups.length" description="该章节还没有小节" />
        <el-collapse v-else v-model="activeGroups">
          <el-collapse-item v-for="g in groups" :key="g.key" :name="g.key">
            <template #title>
              <div class="group-head">
                <span class="group-name">{{ g.name }}</span>
                <el-tag size="small" type="info">{{ g.items.length }} 个知识点</el-tag>
                <el-button
                  v-if="g.sectionId"
                  text
                  type="primary"
                  size="small"
                  class="group-add"
                  @click.stop="openAddIn(g.sectionId)"
                >＋ 在本小节新建</el-button>
              </div>
            </template>
            <el-table :data="g.items" stripe style="width: 100%" empty-text="本小节还没有知识点">
              <el-table-column prop="name" label="知识点" />
              <el-table-column prop="problem_count" label="母题数" width="100" />
              <el-table-column prop="created_at" label="创建时间" width="180" />
              <el-table-column label="操作" width="260">
                <template #default="scope">
                  <el-button type="primary" size="small" @click="goToProblems(scope.row)">查看母题</el-button>
                  <el-button size="small" @click="openEdit(scope.row)">编辑</el-button>
                  <el-button type="danger" size="small" @click="removeFn(scope.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-collapse-item>
        </el-collapse>
      </div>
    </el-card>

    <el-dialog v-model="showDialog" :title="editingId ? '编辑知识点' : '新建知识点'" width="460px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="所属小节">
          <el-select v-model="form.section_id" style="width: 100%" placeholder="选择小节">
            <el-option v-for="s in sections" :key="s.id" :value="s.id" :label="s.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="知识点名">
          <el-input v-model="form.name" placeholder="例如：洛必达法则" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" @click="submit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getKnowledgePoints, getChapter, getSections, createSection, createKnowledgePoint, updateKnowledgePoint, deleteKnowledgePoint } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const route = useRoute()
const router = useRouter()
const knowledgePoints = ref([])
const sections = ref([])
const chapterName = ref('')
const subjectName = ref('')
const subjectId = ref('')
const showDialog = ref(false)
const editingId = ref('')
const form = ref({ name: '', section_id: '' })
const loading = ref(false)
const activeGroups = ref([])

const pathText = computed(() => [subjectName.value, chapterName.value].filter(Boolean).join(' / '))

// 按小节分组：与小节层级保持一致；历史数据没挂小节的单独归到「未分类」
const groups = computed(() => {
  const known = new Set(sections.value.map((s) => s.id))
  const list = sections.value.map((s) => ({
    key: s.id,
    name: s.name,
    sectionId: s.id,
    items: knowledgePoints.value.filter((kp) => kp.section_id === s.id)
  }))
  const loose = knowledgePoints.value.filter((kp) => !kp.section_id || !known.has(kp.section_id))
  if (loose.length) {
    list.push({ key: '__loose__', name: '未分类（直接挂在章节下）', sectionId: '', items: loose })
  }
  return list
})

onMounted(() => {
  loadKnowledgePoints()
  loadChapter()
  loadSections()
})

const loadSections = async () => {
  try {
    const res = await getSections(route.params.chapterId)
    sections.value = res.data || []
    // 兜底：章节还没有任何小节时自动建一个默认小节，避免新建知识点无从挂载
    if (!sections.value.length) {
      await createSection({ chapter_id: route.params.chapterId, name: '默认小节', order_num: 1 })
      const again = await getSections(route.params.chapterId)
      sections.value = again.data || []
    }
    // 默认全部展开，直接看到每个小节下的知识点
    activeGroups.value = sections.value.map((s) => s.id)
  } catch (error) {
    sections.value = []
  }
}

const loadChapter = async () => {
  try {
    const res = await getChapter(route.params.chapterId)
    chapterName.value = res.data.name
    subjectName.value = res.data.subject_name || ''
    subjectId.value = res.data.subject_id || ''
  } catch (error) {
    chapterName.value = ''
  }
}

const loadKnowledgePoints = async () => {
  loading.value = true
  try {
    const res = await getKnowledgePoints(route.params.chapterId)
    knowledgePoints.value = res.data
  } catch (error) {
    ElMessage.error('加载知识点失败')
  } finally {
    loading.value = false
  }
}

const openAdd = () => {
  editingId.value = ''
  form.value = { name: '', section_id: sections.value[0]?.id || '' }
  showDialog.value = true
}

// 在指定小节下新建知识点
const openAddIn = (sectionId) => {
  editingId.value = ''
  form.value = { name: '', section_id: sectionId }
  showDialog.value = true
}

const openEdit = (row) => {
  editingId.value = row.id
  form.value = { name: row.name, section_id: row.section_id || sections.value[0]?.id || '' }
  showDialog.value = true
}

const submit = async () => {
  if (!form.value.name) {
    ElMessage.warning('请输入知识点名')
    return
  }
  if (!form.value.section_id) {
    ElMessage.warning('请选择所属小节')
    return
  }
  const payload = { section_id: form.value.section_id, name: form.value.name }
  try {
    if (editingId.value) {
      await updateKnowledgePoint(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createKnowledgePoint(payload)
      ElMessage.success('创建成功')
    }
    showDialog.value = false
    loadKnowledgePoints()
  } catch (error) {
    ElMessage.error('保存失败')
  }
}

const removeFn = async (row) => {
  try {
    await ElMessageBox.confirm(`删除「${row.name}」会同时删掉它下面的母题和变题，确定吗？`, '提示', {
      type: 'warning'
    })
    const res = await deleteKnowledgePoint(row.id)
    ElMessage.success(`删除成功，同时清理了 ${res.data.deletedProblems} 道母题`)
    loadKnowledgePoints()
  } catch (error) {
    if (error !== 'cancel') ElMessage.error('删除失败')
  }
}

const goToProblems = (row) => {
  router.push(`/knowledge-points/${row.id}`)
}

const goBack = () => {
  router.push(`/subjects/${subjectId.value}`)
}
</script>

<style scoped>
.group-head {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}
.group-name {
  font-size: 14px;
  font-weight: 600;
}
.group-add {
  margin-left: auto;
  margin-right: 8px;
}
</style>

<style scoped>
.group-head {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}
.group-name {
  font-size: 14px;
  font-weight: 600;
}
.group-add {
  margin-left: auto;
  margin-right: 8px;
}
</style>
