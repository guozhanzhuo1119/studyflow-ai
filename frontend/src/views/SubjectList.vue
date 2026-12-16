<template>
  <div class="home">
    <header class="home-bar">
      <div class="home-bar-left">
        <h1 class="home-title">题库</h1>
        <span class="home-sub">按学科 · 科目 · 章节整理你的错题与笔记</span>
      </div>
      <div class="home-bar-right">
        <el-button size="small" @click="openQuickStart">快速建档</el-button>
        <el-button size="small" type="primary" plain @click="manageDrawer = true">管理目录</el-button>
      </div>
    </header>

    <div v-if="!activeChapter" class="wall" v-loading="loadingTree">
      <section v-for="disc in disciplines" :key="disc.id" class="disc-sec">
        <div class="disc-head">
          <span class="disc-name">{{ disc.name }}</span>
          <span class="disc-meta">{{ disc.subjects.length }} 个科目</span>
          <el-button text size="small" class="disc-note-btn" @click="openNotes('discipline', disc, disc.name)">笔记</el-button>
        </div>
        <div v-for="subject in disc.subjects" :key="subject.id" class="subj-sec">
          <div class="subj-head">
            <span class="subj-name">{{ subject.name }}</span>
            <span class="subj-meta">{{ (subject.chapters || []).length }} 章</span>
            <el-button text size="small" @click="openNotes('subject', subject, subject.name)">笔记</el-button>
            <el-button text size="small" @click="openCreateChapter(subject)">＋章节</el-button>
          </div>
          <div class="ch-grid">
            <article v-for="ch in subject.chapters || []" :key="ch.id" class="ch-card" @click="enterChapter(subject, ch)">
              <div class="ch-card-top">
                <h3 class="ch-name">{{ ch.name }}</h3>
                <span class="ch-badge">题 {{ statOf(ch).total }}</span>
              </div>
              <div class="ch-metrics">
                <span>已答 <b>{{ statOf(ch).done }}</b></span>
                <span>掌握 <b>{{ statOf(ch).mastered }}</b></span>
                <span>正确率 <b>{{ Math.round(statOf(ch).acc * 100) }}%</b></span>
              </div>
              <div class="ch-bar"><i :style="{ width: statOf(ch).pct + '%' }"></i></div>
              <div class="ch-mastery">掌握度 {{ statOf(ch).pct }}%</div>
              <div class="ch-card-foot">
                <el-button size="small" type="primary" plain @click.stop="goChapterKps(ch)">管理知识点</el-button>
                <el-button size="small" @click.stop="openNotes('chapter', ch, ch.name)">笔记</el-button>
              </div>
            </article>
            <div v-if="!subject.chapters || !subject.chapters.length" class="ch-empty">还没有章节，点「＋章节」新建</div>
          </div>
        </div>
      </section>
      <el-empty v-if="!disciplines.length && !loadingTree" description="还没有学科，点右上角「管理目录」新建学科" />
    </div>

    <div v-else class="detail" v-loading="loadingProblems">
      <div class="detail-bar">
        <el-button text size="small" @click="backToWall">← 返回题库</el-button>
        <span class="detail-crumb">{{ activeSubject ? activeSubject.name : '' }} / {{ activeChapter.name }}</span>
        <div class="detail-bar-right">
          <el-button size="small" @click="openNotes('chapter', activeChapter, activeChapter.name)">本章笔记</el-button>
          <el-button size="small" type="primary" plain @click="manageKps">管理知识点</el-button>
        </div>
      </div>
      <div class="detail-head">
        <h2>{{ activeChapter.name }} · 本章题目</h2>
        <div class="detail-meta">共 {{ activeChapter.problems.length }} 题 · 已答 {{ answeredCount }} 题 · 正确率 {{ correctRate }} · 掌握度 {{ progressPercent }}%</div>
      </div>
      <div class="filter-tabs">
        <button v-for="tab in filterTabs" :key="tab.key" class="chip" :class="{ on: filter === tab.key }" @click="onFilter(tab.key)">{{ tab.label }}</button>
      </div>
      <div class="cards" v-if="filteredProblems.length">
        <article v-for="p in filteredProblems" :key="p.id" class="q-card">
          <div class="q-head">
            <span class="q-no">{{ pad(p._no) }}</span>
            <span class="tag diff">{{ diffLabel(p.difficulty) }}</span>
            <span class="tag plain" v-if="p.kp_name">{{ p.kp_name }}</span>
            <span class="q-status" :class="{ done: isAnswered(p) }">{{ isAnswered(p) ? '已作答' : '未作答' }}</span>
          </div>
          <h3 class="q-title">{{ p.title }}</h3>
          <div class="q-foot">
            <div class="q-meta">{{ isAnswered(p) ? `已做 ${p._stats.total} 次 · 正确率 ${Math.round((p._stats.accuracy || 0) * 100)}%` : '未作答 · 仅作题目归档' }}</div>
            <span class="q-kp" v-if="p.kp_name">知识点 · {{ p.kp_name }}</span>
          </div>
        </article>
      </div>
      <div v-else class="empty-box"><p>本章还没有题目，点「管理知识点」新建母题</p></div>
    </div>

    <el-drawer v-model="manageDrawer" title="管理目录" size="440px">
      <div class="mg-root">
        <el-button class="mg-new-root" @click="openCreateDiscipline">＋ 新建学科</el-button>
        <div v-for="disc in disciplines" :key="'m' + disc.id" class="mg-disc">
          <div class="mg-row">
            <span class="mg-label">{{ disc.name }}</span>
            <el-button text size="small" @click="openCreate(disc)">＋科目</el-button>
            <el-button text size="small" @click="openRenameDiscipline(disc)">改名</el-button>
            <el-button text size="small" type="danger" @click="removeDiscipline(disc)">删除</el-button>
          </div>
          <div v-for="subject in disc.subjects" :key="'m' + subject.id" class="mg-subj">
            <div class="mg-row">
              <span class="mg-label">{{ subject.name }}</span>
              <el-button text size="small" @click="openCreateChapter(subject)">＋章节</el-button>
              <el-button text size="small" @click="openRenameSubject(subject)">改名</el-button>
              <el-button text size="small" type="danger" @click="removeSubject(subject)">删除</el-button>
            </div>
            <div v-for="ch in subject.chapters || []" :key="'m' + ch.id" class="mg-ch">
              <div class="mg-row">
                <span class="mg-label mg-click" @click="mgToggleChapter(subject, ch)">{{ ch.expanded ? '▾' : '▸' }} {{ ch.name }}</span>
                <el-button text size="small" @click="openCreateSection(subject, ch)">＋小节</el-button>
                <el-button text size="small" @click="openEditChapter(subject, ch)">改名</el-button>
                <el-button text size="small" type="danger" @click="removeChapter(subject, ch)">删除</el-button>
              </div>
              <template v-if="ch.expanded">
                <div v-for="sec in ch.sections" :key="'m' + sec.id" class="mg-sec">
                  <span class="mg-label">{{ sec.name }}</span>
                  <el-button text size="small" @click="openEditSection(subject, ch, sec)">改名</el-button>
                  <el-button text size="small" type="danger" @click="removeSection(subject, ch, sec)">删除</el-button>
                </div>
              </template>
            </div>
          </div>
        </div>
      </div>
    </el-drawer>

    <el-drawer v-model="notesDrawer" :title="noteTitle" size="480px">
      <div class="notes-top">
        <el-button
          size="small"
          type="primary"
          plain
          :disabled="!noteTarget"
          @click="openCreateItem({ ownerType: noteTarget.ownerType, ownerId: noteTarget.node.id, label: noteTarget.label, items: noteTarget.node.items })"
        >＋ 添加笔记 / 图片 / PDF</el-button>
      </div>
      <div v-if="noteTarget && noteTarget.node.items && noteTarget.node.items.length" class="notes-list">
        <div v-for="it in noteTarget.node.items" :key="it.id" class="note-item" @click="openItem(it)">
          <span class="note-dot" :style="itemIcon(it)"></span>
          <span class="note-name">{{ itemLabel(it) }}</span>
          <el-button text size="small" type="danger" @click.stop="removeItem(noteTarget.node, it)">删除</el-button>
        </div>
      </div>
      <el-empty v-else description="这一层还没有笔记，点上面按钮添加" />
    </el-drawer>

    <!-- 重命名：学科 / 科目 / 章节 / 小节 -->
    <el-dialog
      v-model="showEdit"
      :title="editTitle"
      width="420px"
    >
      <el-form :model="editForm" label-width="80px">
        <el-form-item :label="editLabel">
          <el-input v-model="editForm.name" @keyup.enter="submitEdit" />
        </el-form-item>
        <el-form-item v-if="editTarget?.type === 'chapter' || editTarget?.type === 'section' || editTarget?.type === 'discipline'" label="排序">
          <el-input-number v-model="editForm.order_num" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" :loading="savingEdit" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新建小节 -->
    <el-dialog v-model="showCreateSection" :title="`新建小节 · ${sectionTarget?.chapter?.name || ''}`" width="420px">
      <el-form :model="sectionForm" label-width="80px">
        <el-form-item label="小节名称">
          <el-input v-model="sectionForm.name" placeholder="例如：2.1 定积分的概念" @keyup.enter="submitCreateSection" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="sectionForm.order_num" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateSection = false">取消</el-button>
        <el-button type="primary" :loading="creatingSection" @click="submitCreateSection">创建</el-button>
      </template>
    </el-dialog>

    <!-- 新建章节 -->
    <el-dialog v-model="showCreateChapter" :title="`新建章节 · ${chapterTarget?.name || ''}`" width="420px">
      <el-form :model="chapterForm" label-width="80px">
        <el-form-item label="章节名称">
          <el-input v-model="chapterForm.name" placeholder="例如：第二章 一元函数积分学" @keyup.enter="submitCreateChapter" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="chapterForm.order_num" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateChapter = false">取消</el-button>
        <el-button type="primary" :loading="creatingChapter" @click="submitCreateChapter">创建</el-button>
      </template>
    </el-dialog>

    <!-- 快速建档：跳过层级，一键建到最底层 -->
    <el-dialog v-model="showQuickStart" title="快速建档" width="480px">
      <p style="margin: 0 0 14px; color: var(--sf-text-muted); font-size: 13px; line-height: 1.6">
        不想一层层建学科 / 科目 / 章节？输入一个名字，自动补全中间层（默认放进「未分类」里，随时可以改名），直达最底层小节。
      </p>
      <el-form label-width="80px">
        <el-form-item label="目标学科">
          <el-select v-model="quickDisciplineId" style="width: 100%" placeholder="未分类（默认）" clearable>
            <el-option
              v-for="disc in disciplines"
              :key="disc.id"
              :label="disc.name"
              :value="disc.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="quickName" placeholder="例如：变现积分" @keyup.enter="submitQuickStart" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showQuickStart = false">取消</el-button>
        <el-button type="primary" :loading="quickLoading" @click="submitQuickStart">一键创建</el-button>
      </template>
    </el-dialog>

    <!-- 新建学习条目（文本笔记 / 上传文件，可挂在任意层） -->
    <el-dialog v-model="showItemCreate" :title="`插入内容 · ${itemTarget?.label || ''}`" width="500px">
      <el-form label-width="80px">
        <el-form-item label="类型">
          <el-radio-group v-model="itemForm.type">
            <el-radio-button value="text">文本笔记</el-radio-button>
            <el-radio-button value="file">上传文件</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="itemForm.name" placeholder="例如：变限积分求导笔记" @keyup.enter="submitCreateItem" />
        </el-form-item>
        <el-form-item v-if="itemForm.type === 'text'" label="内容">
          <el-input v-model="itemForm.content" type="textarea" :rows="10" placeholder="写下你的理解、总结、易错点…" />
        </el-form-item>
        <el-form-item v-else label="文件">
          <div style="width: 100%">
            <input
              ref="imageInput"
              type="file"
              @change="onItemImageChange"
            />
            <div style="font-size: 12px; color: var(--sf-text-muted); margin-top: 6px">
              支持 PDF、图片、Word、Markdown 等，自动识别类型{{ itemForm.file ? `；已选择：${itemForm.file.name}` : '' }}
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showItemCreate = false">取消</el-button>
        <el-button type="primary" :loading="creatingItem" @click="submitCreateItem">创建</el-button>
      </template>
    </el-dialog>

    <!-- 查看 / 编辑学习条目 -->
    <el-dialog v-model="showItemView" :title="viewingItem?.name || '学习条目'" width="640px">
      <template v-if="viewingItem?.type === 'text'">
        <el-input v-model="viewContent" type="textarea" :rows="16" placeholder="空笔记" />
      </template>
      <template v-else-if="viewingItem?.type === 'image'">
        <div style="text-align: center">
          <el-image
            :src="withToken(viewingItem.file_path)"
            :preview-src-list="[withToken(viewingItem.file_path)]"
            fit="contain"
            style="max-width: 100%; max-height: 60vh"
          >
            <template #error>
              <div style="color: var(--sf-text-muted); padding: 30px">图片加载失败</div>
            </template>
          </el-image>
          <div style="font-size: 12px; color: var(--sf-text-muted); margin-top: 8px">
            点击图片可放大查看
          </div>
        </div>
      </template>
      <template v-else-if="viewingItem?.type === 'pdf'">
        <iframe
          :src="withToken(viewingItem.file_path)"
          style="width: 100%; height: 60vh; border: none; border-radius: 6px; background: #fff"
        ></iframe>
        <div style="font-size: 12px; color: var(--sf-text-muted); margin-top: 8px">
          {{ viewingItem.file_name }}
          <el-link type="primary" :href="withToken(viewingItem.file_path)" target="_blank" style="margin-left: 8px; vertical-align: baseline">新窗口打开</el-link>
        </div>
      </template>
      <template v-else-if="isTextFile(viewingItem)">
        <div v-loading="viewTextLoading" class="text-file-view">
          <el-alert v-if="viewTextError" :title="viewTextError" type="error" :closable="false" />
          <MarkdownViewer v-else-if="isMarkdownFile(viewingItem)" :source="viewText" />
          <pre v-else class="text-file-pre">{{ viewText }}</pre>
        </div>
        <div class="file-meta">
          {{ viewingItem.file_name }} · {{ viewText.length }} 字符
          <el-link type="primary" :href="withToken(viewingItem.file_path)" target="_blank" style="margin-left: 8px; vertical-align: baseline">新窗口打开</el-link>
          <el-link type="primary" :href="withToken(viewingItem.file_path)" download style="margin-left: 8px; vertical-align: baseline">下载</el-link>
        </div>
      </template>
      <template v-else-if="viewingItem">
        <div style="text-align: center; padding: 30px 0">
          <div style="font-size: 40px">📄</div>
          <div style="margin: 10px 0; color: var(--sf-text-muted); font-size: 13px">{{ viewingItem.file_name || viewingItem.name }}</div>
          <div style="margin-bottom: 14px; color: var(--sf-text-muted); font-size: 12px">
            Word / Excel / PPT 这类二进制文档浏览器无法内嵌预览，请下载后用本地应用打开
          </div>
          <el-link type="primary" :href="withToken(viewingItem.file_path)" target="_blank">下载文件</el-link>
        </div>
      </template>
      <template #footer>
        <el-button type="danger" plain @click="removeItemFromView">删除</el-button>
        <el-button v-if="viewingItem?.type === 'text'" type="primary" :loading="savingItem" @click="saveItemContent">保存内容</el-button>
        <el-button @click="showItemView = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 新建学科 -->
    <el-dialog v-model="showCreateDisc" title="新建学科" width="420px">
      <el-form :model="discForm" label-width="80px">
        <el-form-item label="学科名称">
          <el-input v-model="discForm.name" placeholder="例如：考研数学 / 408 / 英语" @keyup.enter="submitCreateDisc" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="discForm.description" type="textarea" :rows="2" placeholder="可留空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDisc = false">取消</el-button>
        <el-button type="primary" :loading="creatingDisc" @click="submitCreateDisc">创建</el-button>
      </template>
    </el-dialog>

    <!-- 新建科目 -->
    <el-dialog v-model="showCreate" title="新建科目" width="420px">
      <el-form :model="subjectForm" label-width="80px">
        <el-form-item label="所属学科">
          <el-select v-model="subjectForm.discipline_id" style="width: 100%">
            <el-option v-for="d in disciplines" :key="d.id" :value="d.id" :label="d.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="科目名称">
          <el-input v-model="subjectForm.name" placeholder="例如：高等数学 / 计算机网络" @keyup.enter="submitCreate" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="subjectForm.description" type="textarea" :rows="2" placeholder="可留空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>


  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  getDisciplines, createDiscipline, updateDiscipline, deleteDiscipline,
  getSubjects, getSubject, getChapters, getSections, createSection, updateSection, deleteSection,
  getKnowledgePoints, getProblems,
  getAttemptOverview,
  createSubject, deleteSubject, updateSubject,
  createChapter, updateChapter, deleteChapter,
  getStudyItems, createStudyItemText, createStudyItemFile, updateStudyItem, deleteStudyItem,
  getProgress
} from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import MarkdownViewer from '../components/MarkdownViewer.vue'
import { withToken } from '../api'

const router = useRouter()
const route = useRoute()

// ---------- 目录树：学科 → 科目 → 章节 → 小节 ----------
const rootOpen = ref(true)
const disciplines = ref([])
const activeSubject = ref(null)
const activeChapter = ref(null)
const loadingProblems = ref(false)

// 题目作答统计：problem_id -> {total, accuracy}
const statsMap = ref({})

// ---------- 首页卡片墙 ----------
const manageDrawer = ref(false)
const notesDrawer = ref(false)
const noteTarget = ref(null) // { ownerType: 'discipline'|'subject'|'chapter', node, label }
const noteTitle = computed(() => {
  const t = noteTarget.value
  if (!t) return '笔记'
  const prefix = { discipline: '学科笔记', subject: '科目笔记', chapter: '本章笔记' }[t.ownerType] || '笔记'
  return `${prefix} · ${t.label}`
})
const progressMap = ref({})
const loadingTree = ref(false)

const loadProgress = async () => {
  try {
    const res = await getProgress()
    const map = {}
    for (const sub of (res.data && res.data.subjects) || []) {
      for (const ch of sub.chapters || []) map[ch.id] = ch
    }
    progressMap.value = map
  } catch (e) { /* 统计失败不影响卡片墙 */ }
}

const statOf = (ch) => {
  const p = progressMap.value[ch && ch.id] || {}
  const total = p.total_problems || 0
  const done = p.attempted_problems || 0
  const mastered = p.mastered_problems || 0
  return {
    total: total,
    done: done,
    mastered: mastered,
    acc: p.accuracy || 0,
    pct: total ? Math.round(mastered / total * 100) : 0
  }
}

const enterChapter = async (subject, chapter) => {
  activeSubject.value = subject
  activeChapter.value = chapter
  filter.value = 'all'
  if (!chapter.sectionsFetched) await toggleChapter(chapter)
  if (!chapter.loaded) await loadChapterProblems(chapter)
  chapter.problems.forEach((p) => { p._stats = statsMap.value[p.id] || null })
}

const backToWall = () => {
  activeChapter.value = null
  activeSubject.value = null
}

// 统一打开任意层级的笔记抽屉：学科 / 科目 / 章节
const openNotes = async (ownerType, node, label) => {
  noteTarget.value = { ownerType, node, label }
  if (!node.itemsLoaded) {
    await loadItemsFor(node, ownerType)
    node.itemsLoaded = true
  }
  notesDrawer.value = true
}

const mgToggleChapter = async (subject, chapter) => {
  if (!chapter.sectionsFetched) await toggleChapter(chapter)
  else chapter.expanded = !chapter.expanded
}

const pad = (n) => String(n).padStart(2, '0')

// ---------- 侧栏宽度：可拖拽调整，解决长名称看不全 ----------
const sideWidth = ref(262)
const resizing = ref(false)

const startResize = (e) => {
  e.preventDefault()
  resizing.value = true
  const startX = e.clientX
  const startW = sideWidth.value
  const onMove = (ev) => {
    sideWidth.value = Math.min(520, Math.max(200, startW + (ev.clientX - startX)))
  }
  const onUp = () => {
    resizing.value = false
    document.body.style.cursor = ''
    document.body.style.userSelect = ''
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
  }
  document.body.style.cursor = 'col-resize'
  document.body.style.userSelect = 'none'
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

const loadTree = async () => {
  loadingTree.value = true
  try {
    const [dRes, sRes] = await Promise.all([getDisciplines(), getSubjects()])
    const byDisc = new Map()
    disciplines.value = []
    for (const d of dRes.data || []) {
      const node = {
        id: d.id,
        name: d.name,
        description: d.description,
        order_num: d.order_num || 0,
        expanded: true,
        subjects: [],
        items: []
      }
      byDisc.set(d.id, node)
      disciplines.value.push(node)
    }
    for (const s of sRes.data || []) {
      const node = {
        id: s.id,
        name: s.name,
        disciplineId: s.discipline_id,
        expanded: true,
        chapters: [],
        chaptersFetched: false,
        items: []
      }
      const parent = byDisc.get(s.discipline_id) || disciplines.value[0]
      if (parent) parent.subjects.push(node)
    }
    // 卡片墙需要所有科目的章节，逐个加载
    for (const disc of disciplines.value) {
      for (const subject of disc.subjects) {
        if (!subject.chaptersFetched) {
          try {
            const res = await getChapters(subject.id)
            subject.chapters = (res.data || []).map((c) => ({
              id: c.id,
              name: c.name,
              order_num: c.order_num || 0,
              expanded: false,
              sections: [],
              sectionsFetched: false,
              total: null,
              problems: [],
              items: []
            }))
            subject.chaptersFetched = true
          } catch (error) {
            subject.chaptersFetched = true
          }
        }
      }
    }
  } catch (error) {
    ElMessage.error('加载题库结构失败')
  } finally {
    loadingTree.value = false
  }
}

// 拉取挂在某层的文件条目（学科/科目/章节通用；小节在 toggleSection 里拉）
const loadItemsFor = async (node, ownerType) => {
  try {
    const res = await getStudyItems({ owner_type: ownerType, owner_id: node.id })
    node.items = res.data || []
  } catch (error) {
    node.items = node.items || []
  }
}

const toggleDiscipline = async (disc) => {
  disc.expanded = !disc.expanded
  if (disc.expanded && !disc.itemsLoaded) {
    await loadItemsFor(disc, 'discipline')
    disc.itemsLoaded = true
  }
}

const toggleSubject = async (subject) => {
  subject.expanded = !subject.expanded
  if (subject.expanded && !subject.chaptersFetched) {
    try {
      const res = await getChapters(subject.id)
      subject.chapters = (res.data || []).map((c) => ({
        id: c.id,
        name: c.name,
        order_num: c.order_num || 0,
        expanded: false,
        sections: [],
        sectionsFetched: false,
        total: null,
        problems: [],
        items: []
      }))
      subject.chaptersFetched = true
    } catch (error) {
      ElMessage.error('加载章节失败')
    }
  }
  if (subject.expanded && !subject.itemsLoaded) {
    await loadItemsFor(subject, 'subject')
    subject.itemsLoaded = true
  }
}

const toggleChapter = async (chapter) => {
  chapter.expanded = !chapter.expanded
  if (chapter.expanded && !chapter.sectionsFetched) {
    try {
      const res = await getSections(chapter.id)
      chapter.sections = (res.data || []).map((s) => ({
        id: s.id,
        name: s.name,
        order_num: s.order_num || 0,
        expanded: false,
        loaded: false,
        total: null,
        problems: [],
        items: []
      }))
      chapter.sectionsFetched = true
    } catch (error) {
      ElMessage.error('加载小节失败')
    }
  }
  if (chapter.expanded && !chapter.itemsLoaded) {
    await loadItemsFor(chapter, 'chapter')
    chapter.itemsLoaded = true
  }
}

const toggleSection = async (subject, chapter, section) => {
  section.expanded = !section.expanded
  if (section.expanded && !section.loaded) {
    loadingProblems.value = true
    try {
      const kpRes = await getKnowledgePoints(chapter.id, section.id)
      const kps = kpRes.data || []
      const problems = []
      for (const kp of kps) {
        const pRes = await getProblems(kp.id)
        for (const p of pRes.data || []) {
          problems.push({ ...p, kp_name: kp.name })
        }
        try {
          const sRes = await getAttemptOverview({ knowledge_point_id: kp.id })
          const st = sRes.data.stats || {}
          for (const [pid, v] of Object.entries(st)) statsMap.value[pid] = v
        } catch (error) { /* 统计失败不影响列表 */ }
      }
      problems.forEach((p, i) => {
        p._no = i + 1
        p._stats = statsMap.value[p.id] || null
      })
      section.problems = problems
      section.total = problems.length
      // 学习条目（文本笔记/图片）：与题目并列，按 owner_type + owner_id 精确查本节
      try {
        const itemRes = await getStudyItems({ owner_type: 'section', owner_id: section.id })
        section.items = itemRes.data || []
      } catch (error) {
        section.items = []
      }
      section.loaded = true
    } catch (error) {
      ElMessage.error('加载本节内容失败')
    } finally {
      loadingProblems.value = false
    }
  }
}

// 右侧面板：按章节聚合全部小节的题目（知识点接口按章节查会返回其所有小节的知识点）
const loadChapterProblems = async (chapter) => {
  loadingProblems.value = true
  try {
    const kpRes = await getKnowledgePoints(chapter.id)
    const kps = kpRes.data || []
    const problems = []
    for (const kp of kps) {
      const pRes = await getProblems(kp.id)
      for (const p of pRes.data || []) {
        problems.push({ ...p, kp_name: kp.name })
      }
      try {
        const sRes = await getAttemptOverview({ knowledge_point_id: kp.id })
        const st = sRes.data.stats || {}
        for (const [pid, v] of Object.entries(st)) statsMap.value[pid] = v
      } catch (error) { /* 统计失败不影响列表 */ }
    }
    problems.forEach((p, i) => {
      p._no = i + 1
      p._stats = statsMap.value[p.id] || null
    })
    chapter.problems = problems
    chapter.total = problems.length
    chapter.loaded = true
  } catch (error) {
    ElMessage.error('加载本章题目失败')
  } finally {
    loadingProblems.value = false
  }
}

const selectChapter = async (subject, chapter) => {
  // 点击章节行 = 切换展开/收起；展开时才选中并加载题目
  if (chapter.expanded && chapter.sectionsFetched) {
    chapter.expanded = false
    return
  }
  activeSubject.value = subject
  activeChapter.value = chapter
  if (!chapter.sectionsFetched) await toggleChapter(chapter)
  else chapter.expanded = true
  if (!chapter.loaded) await loadChapterProblems(chapter)
  chapter.problems.forEach((p) => { p._stats = statsMap.value[p.id] || null })
}

// ---------- 右侧列表 ----------
const filter = ref('all')
const filterTabs = [
  { key: 'all', label: '全部' },
  { key: 'todo', label: '未作答' },
  { key: 'done', label: '已作答' },
  { key: 'wrong', label: '错题' }
]

const onFilter = (key) => {
  if (key === 'wrong') {
    router.push('/wrong-book')
    return
  }
  filter.value = key
}

const isAnswered = (p) => !!(p._stats && p._stats.total > 0)

const filteredProblems = computed(() => {
  const list = activeChapter.value?.problems || []
  if (filter.value === 'todo') return list.filter((p) => !isAnswered(p))
  if (filter.value === 'done') return list.filter((p) => isAnswered(p))
  return list
})

const answeredCount = computed(() =>
  (activeChapter.value?.problems || []).filter(isAnswered).length
)

const correctRate = computed(() => {
  const list = (activeChapter.value?.problems || []).filter(isAnswered)
  if (!list.length) return '暂无'
  const acc = list.reduce((sum, p) => sum + (p._stats.accuracy || 0), 0) / list.length
  return Math.round(acc * 100) + '%'
})

const progressPercent = computed(() => {
  const total = activeChapter.value?.problems.length || 0
  if (!total) return 0
  const answered = (activeChapter.value?.problems || []).filter(
    (p) => isAnswered(p) && (p._stats.accuracy || 0) >= 0.6
  ).length
  return Math.round((answered / total) * 100)
})

const diffLabel = (d) => {
  const n = Number(d)
  if (!n) return '练习'
  if (n <= 2) return '入门'
  if (n === 3) return '进阶'
  return '挑战'
}

// ---------- 管理知识点 ----------
const goChapterKps = (chapter) => {
  if (!chapter) return
  router.push(`/chapters/${chapter.id}`)
}

// ---------- 快速建档：跳过层级，一键建到最底层 ----------
const showQuickStart = ref(false)
const quickLoading = ref(false)
const quickName = ref('')
const quickDisciplineId = ref('')

const openQuickStart = () => {
  quickName.value = ''
  quickDisciplineId.value = ''
  showQuickStart.value = true
}

// 确保「未分类」链（学科→科目→章节）存在，返回后端实体；targetDiscId 可指定已有学科
const ensureDefaultChain = async (targetDiscId = '') => {
  // 学科
  let disc
  if (targetDiscId) {
    const res = await getDiscipline(targetDiscId)
    disc = res.data
  } else {
    const res = await getDisciplines()
    disc = (res.data || []).find((d) => d.name === '未分类')
    if (!disc) {
      const created = await createDiscipline({ name: '未分类', description: '快速建档的默认层级，可随时改名或移动', order_num: 999 })
      disc = created.data
    }
  }
  // 科目
  const subRes = await getSubjects(disc.id)
  let subject = (subRes.data || []).find((s) => s.name === '未分类')
  if (!subject) {
    const created = await createSubject({ name: '未分类', description: '', discipline_id: disc.id })
    subject = created.data
  }
  // 章节
  const chRes = await getChapters(subject.id)
  let chapter = (chRes.data || []).find((c) => c.name === '未分类')
  if (!chapter) {
    const created = await createChapter({ subject_id: subject.id, name: '未分类', order_num: 999 })
    chapter = created.data
  }
  return { disc, subject, chapter }
}

const submitQuickStart = async () => {
  const name = quickName.value.trim()
  if (!name) {
    ElMessage.warning('请输入名称')
    return
  }
  quickLoading.value = true
  try {
    const { disc, subject, chapter } = await ensureDefaultChain(quickDisciplineId.value)
    const res = await createSection({ chapter_id: chapter.id, name, order_num: 0 })
    const section = res.data

    // 就地同步树节点并展开到新小节（不整树刷新）
    let discNode = disciplines.value.find((d) => d.id === disc.id)
    if (!discNode) {
      discNode = { id: disc.id, name: disc.name, description: disc.description, order_num: disc.order_num || 0, expanded: true, subjects: [], items: [] }
      disciplines.value.push(discNode)
    }
    discNode.expanded = true
    let subNode = discNode.subjects.find((s) => s.id === subject.id)
    if (!subNode) {
      subNode = { id: subject.id, name: subject.name, disciplineId: subject.discipline_id, expanded: true, chapters: [], chaptersFetched: false, items: [] }
      discNode.subjects.push(subNode)
    }
    if (!subNode.chaptersFetched) {
      subNode.expanded = false
      await toggleSubject(subNode) // 拉取章节列表
    }
    subNode.expanded = true
    let chNode = subNode.chapters.find((c) => c.id === chapter.id)
    if (!chNode) {
      chNode = { id: chapter.id, name: chapter.name, order_num: chapter.order_num || 0, expanded: false, sections: [], sectionsFetched: false, total: null, problems: [], items: [] }
      subNode.chapters.push(chNode)
    }
    if (!chNode.sectionsFetched) {
      chNode.expanded = false
      await toggleChapter(chNode) // 拉取小节列表
    }
    chNode.expanded = false // selectChapter 会展开并选中它
    chNode.sections.push({
      id: section.id,
      name: section.name,
      order_num: section.order_num || 0,
      expanded: false,
      loaded: false,
      total: null,
      problems: [],
      items: []
    })
    await selectChapter(subNode, chNode)
    rootOpen.value = true
    showQuickStart.value = false
    ElMessage.success(`已创建「${name}」(${disc.name} / ${subject.name} / ${chapter.name})，点小节即可添加笔记、图片或出题`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '快速建档失败，请稍后重试')
  } finally {
    quickLoading.value = false
  }
}

// ---------- 新建学科 ----------
const showCreateDisc = ref(false)
const creatingDisc = ref(false)
const discForm = ref({ name: '', description: '' })

const openCreateDiscipline = () => {
  discForm.value = { name: '', description: '' }
  showCreateDisc.value = true
}

const submitCreateDisc = async () => {
  if (!discForm.value.name) {
    ElMessage.warning('请输入学科名称')
    return
  }
  creatingDisc.value = true
  try {
    const res = await createDiscipline(discForm.value)
    disciplines.value.push({
      id: res.data.id,
      name: res.data.name,
      description: res.data.description,
      order_num: res.data.order_num || 0,
      expanded: true,
      subjects: [],
      items: []
    })
    showCreateDisc.value = false
    ElMessage.success(`学科「${res.data.name}」已创建`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '创建学科失败，请稍后重试')
  } finally {
    creatingDisc.value = false
  }
}

// ---------- 新建科目 ----------
const showCreate = ref(false)
const creating = ref(false)
const subjectForm = ref({ name: '', description: '', discipline_id: '' })
const subjectTarget = ref(null)

const openCreate = (disc) => {
  subjectTarget.value = disc
  subjectForm.value = { name: '', description: '', discipline_id: disc.id }
  showCreate.value = true
}

const submitCreate = async () => {
  if (!subjectForm.value.name) {
    ElMessage.warning('请输入科目名称')
    return
  }
  creating.value = true
  try {
    const res = await createSubject(subjectForm.value)
    const subject = res.data
    const parent = disciplines.value.find((d) => d.id === (subject.discipline_id || subjectForm.value.discipline_id))
      || subjectTarget.value
    if (parent) {
      parent.subjects.push({
        id: subject.id,
        name: subject.name,
        disciplineId: subject.discipline_id,
        expanded: false,
        chapters: [],
        chaptersFetched: false,
        items: []
      })
      parent.expanded = true
    }
    showCreate.value = false
    ElMessage.success(`科目「${subject.name}」已创建`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '创建科目失败，请稍后重试')
  } finally {
    creating.value = false
  }
}

// ---------- 新建章节 ----------
const showCreateChapter = ref(false)
const creatingChapter = ref(false)
const chapterTarget = ref(null)
const chapterForm = ref({ name: '', order_num: 0 })

const openCreateChapter = (subject) => {
  chapterTarget.value = subject
  chapterForm.value = { name: '', order_num: subject.chapters.length }
  showCreateChapter.value = true
}

const submitCreateChapter = async () => {
  const subject = chapterTarget.value
  if (!subject) return
  if (!chapterForm.value.name) {
    ElMessage.warning('请输入章节名称')
    return
  }
  creatingChapter.value = true
  try {
    await createChapter({
      subject_id: subject.id,
      name: chapterForm.value.name,
      order_num: chapterForm.value.order_num || 0
    })
    await refreshSubjectChapters(subject)
    showCreateChapter.value = false
    ElMessage.success(`章节「${chapterForm.value.name}」已创建`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '创建章节失败，请稍后重试')
  } finally {
    creatingChapter.value = false
  }
}

// ---------- 新建小节 ----------
const showCreateSection = ref(false)
const creatingSection = ref(false)
const sectionTarget = ref(null) // { subject, chapter }
const sectionForm = ref({ name: '', order_num: 0 })

const openCreateSection = (subject, chapter) => {
  sectionTarget.value = { subject, chapter }
  sectionForm.value = { name: '', order_num: chapter.sections.length }
  showCreateSection.value = true
}

const submitCreateSection = async () => {
  const target = sectionTarget.value
  if (!target) return
  if (!sectionForm.value.name) {
    ElMessage.warning('请输入小节名称')
    return
  }
  creatingSection.value = true
  try {
    await createSection({
      chapter_id: target.chapter.id,
      name: sectionForm.value.name,
      order_num: sectionForm.value.order_num || 0
    })
    await refreshChapterSections(target.subject, target.chapter)
    if (activeChapter.value?.id === target.chapter.id) {
      await loadChapterProblems(target.chapter)
    }
    showCreateSection.value = false
    ElMessage.success(`小节「${sectionForm.value.name}」已创建`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '创建小节失败，请稍后重试')
  } finally {
    creatingSection.value = false
  }
}

// ---------- 重命名：学科 / 科目 / 章节 / 小节 ----------
const showEdit = ref(false)
const savingEdit = ref(false)
const editTarget = ref(null) // { type: 'discipline'|'subject'|'chapter'|'section', ... }
const editForm = ref({ name: '', order_num: 0 })

const editTitle = computed(() => ({
  discipline: '重命名学科',
  subject: '重命名科目',
  chapter: '重命名章节',
  section: '重命名小节'
}[editTarget.value?.type] || '重命名'))

const editLabel = computed(() => ({
  discipline: '学科名称',
  subject: '科目名称',
  chapter: '章节名称',
  section: '小节名称'
}[editTarget.value?.type] || '名称'))

// 重新拉取某科目的章节列表（保持展开）
const refreshSubjectChapters = async (subject) => {
  const res = await getChapters(subject.id)
  subject.chapters = (res.data || []).map((c) => ({
    id: c.id,
    name: c.name,
    order_num: c.order_num || 0,
    expanded: false,
    sections: [],
    sectionsFetched: false,
    total: null,
    problems: []
  }))
  subject.chaptersFetched = true
  subject.expanded = true
  return subject.chapters
}

// 重新拉取某章节的小节列表（保持展开）
const refreshChapterSections = async (subject, chapter) => {
  const res = await getSections(chapter.id)
  chapter.sections = (res.data || []).map((s) => ({
    id: s.id,
    name: s.name,
    order_num: s.order_num || 0,
    expanded: false,
    loaded: false,
    total: null,
    problems: [],
    items: []
  }))
  chapter.sectionsFetched = true
  chapter.expanded = true
  return chapter.sections
}

const openRenameDiscipline = (disc) => {
  editTarget.value = { type: 'discipline', disc }
  editForm.value = { name: disc.name, order_num: disc.order_num || 0 }
  showEdit.value = true
}

const openRenameSubject = (subject) => {
  editTarget.value = { type: 'subject', subject }
  editForm.value = { name: subject.name, order_num: 0 }
  showEdit.value = true
}

const openEditChapter = (subject, chapter) => {
  editTarget.value = { type: 'chapter', subject, chapter }
  editForm.value = { name: chapter.name, order_num: chapter.order_num || 0 }
  showEdit.value = true
}

const openEditSection = (subject, chapter, section) => {
  editTarget.value = { type: 'section', subject, chapter, section }
  editForm.value = { name: section.name, order_num: section.order_num || 0 }
  showEdit.value = true
}

const submitEdit = async () => {
  const target = editTarget.value
  if (!target) return
  if (!editForm.value.name) {
    ElMessage.warning('名称不能为空')
    return
  }
  savingEdit.value = true
  try {
    if (target.type === 'discipline') {
      await updateDiscipline(target.disc.id, {
        name: editForm.value.name,
        description: target.disc.description ?? '',
        order_num: editForm.value.order_num || 0
      })
      target.disc.name = editForm.value.name
      ElMessage.success('学科已重命名')
    } else if (target.type === 'subject') {
      // 后端 update 会整体覆盖 description，先取旧值再一起提交
      const detail = await getSubject(target.subject.id)
      await updateSubject(target.subject.id, {
        name: editForm.value.name,
        description: detail.data?.description ?? ''
      })
      target.subject.name = editForm.value.name
      ElMessage.success('科目已重命名')
    } else if (target.type === 'chapter') {
      await updateChapter(target.chapter.id, {
        subject_id: target.subject.id,
        name: editForm.value.name,
        order_num: editForm.value.order_num || 0
      })
      await refreshSubjectChapters(target.subject)
      if (activeChapter.value?.id === target.chapter.id) {
        const fresh = target.subject.chapters.find((c) => c.id === target.chapter.id)
        if (fresh) {
          fresh.problems = target.chapter.problems
          fresh.loaded = target.chapter.loaded
          fresh.total = target.chapter.total
          fresh.expanded = true
          activeChapter.value = fresh
        }
      }
      ElMessage.success('章节已更新')
    } else if (target.type === 'section') {
      await updateSection(target.section.id, {
        chapter_id: target.chapter.id,
        name: editForm.value.name,
        order_num: editForm.value.order_num || 0
      })
      await refreshChapterSections(target.subject, target.chapter)
      ElMessage.success('小节已更新')
    }
    showEdit.value = false
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '保存失败，请稍后重试')
  } finally {
    savingEdit.value = false
  }
}

// ---------- 学习条目：任意层级的文本笔记 / 图片 / PDF / 文档 ----------
const showItemCreate = ref(false)
const creatingItem = ref(false)
const itemTarget = ref(null) // { ownerType, ownerId, label, items }
const itemForm = ref({ type: 'text', name: '', content: '', file: null })
const imageInput = ref(null)

const showItemView = ref(false)
const savingItem = ref(false)
const viewingItem = ref(null) // 后端返回的条目对象
const viewContent = ref('')
const viewText = ref('')
const viewTextLoading = ref(false)
const viewTextError = ref('')

// 文本类文件（.md/.txt/代码等）在线预览
const TEXT_EXTS = new Set([
  'md', 'markdown', 'txt', 'log', 'json', 'xml', 'yml', 'yaml', 'csv',
  'sql', 'java', 'js', 'ts', 'vue', 'py', 'c', 'cpp', 'h', 'go', 'rs',
  'sh', 'bat', 'html', 'css', 'properties', 'ini', 'conf'
])
const MD_EXTS = new Set(['md', 'markdown'])

// 从原始文件名取扩展名（file_name 优先，其次 name / file_path）
const fileExtOf = (item) => {
  if (!item) return ''
  const raw = item.file_name || item.file_path || item.name || ''
  const clean = String(raw).split('?')[0]
  const dot = clean.lastIndexOf('.')
  return dot >= 0 ? clean.slice(dot + 1).toLowerCase() : ''
}
const isTextFile = (item) => !!item && item.type !== 'text' && TEXT_EXTS.has(fileExtOf(item))
const isMarkdownFile = (item) => MD_EXTS.has(fileExtOf(item))

// 条目在树上的图标颜色与显示名
const itemIcon = (it) => {
  const colors = { text: '#8FA7F0', image: '#E8B45A', pdf: '#F56C6C', file: '#9AA4B2' }
  return { color: colors[it.type] || '#9AA4B2' }
}
const itemLabel = (it) => {
  const suffix = { text: '.md', image: '.图', pdf: '.pdf' }
  if (it.type === 'file') {
    const ext = fileExtOf(it)
    // 名字里已经带了同一个扩展名就不重复追加
    if (!ext || it.name.toLowerCase().endsWith('.' + ext)) return it.name
    return it.name + '.' + ext
  }
  return it.name + (suffix[it.type] || '')
}

const openCreateItem = (target) => {
  itemTarget.value = target
  itemForm.value = { type: 'text', name: '', content: '', file: null }
  showItemCreate.value = true
}

const onItemImageChange = (event) => {
  const file = event.target.files && event.target.files[0]
  itemForm.value.file = file || null
}

const submitCreateItem = async () => {
  const target = itemTarget.value
  if (!target) return
  if (!itemForm.value.name || !itemForm.value.name.trim()) {
    ElMessage.warning('请填写条目名称')
    return
  }
  creatingItem.value = true
  try {
    let item
    if (itemForm.value.type === 'text') {
      const res = await createStudyItemText({
        name: itemForm.value.name.trim(),
        owner_type: target.ownerType,
        owner_id: target.ownerId,
        content: itemForm.value.content || ''
      })
      item = res.data
    } else {
      if (!itemForm.value.file) {
        ElMessage.warning('请选择要上传的文件')
        creatingItem.value = false
        return
      }
      const res = await createStudyItemFile(itemForm.value.name.trim(), target.ownerType, target.ownerId, itemForm.value.file)
      item = res.data
    }
    if (!target.items) target.items = []
    target.items.push(item)
    showItemCreate.value = false
    ElMessage.success(`「${item.name}」已添加到「${target.label}」`)
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '创建失败，请稍后重试')
  } finally {
    creatingItem.value = false
  }
}

const openItem = (item) => {
  viewingItem.value = item
  viewContent.value = item.type === 'text' ? (item.content || '') : ''
  viewText.value = ''
  viewTextError.value = ''
  showItemView.value = true
  if (isTextFile(item)) loadTextFile(item)
}

// 文本类文件：直接按静态地址取原文，前端渲染（md 走 MarkdownViewer）
const loadTextFile = async (item) => {
  viewTextLoading.value = true
  try {
    const res = await fetch(withToken(item.file_path))
    if (!res.ok) throw new Error('HTTP ' + res.status)
    const text = await res.text()
    const LIMIT = 500000
    viewText.value = text.length > LIMIT
      ? text.slice(0, LIMIT) + '\n\n…（文件过长，已截断，完整内容请下载查看）'
      : text
  } catch (e) {
    viewTextError.value = '文件读取失败：' + (e.message || '未知错误') + '，可下载后查看'
  } finally {
    viewTextLoading.value = false
  }
}

const saveItemContent = async () => {
  const item = viewingItem.value
  if (!item) return
  savingItem.value = true
  try {
    await updateStudyItem(item.id, { name: item.name, content: viewContent.value })
    item.content = viewContent.value
    item.updated_at = new Date().toISOString()
    ElMessage.success('已保存')
    showItemView.value = false
  } catch (error) {
    ElMessage.error(error.response?.data?.detail || '保存失败，请稍后重试')
  } finally {
    savingItem.value = false
  }
}

const removeItem = async (ownerNode, item) => {
  try {
    await ElMessageBox.confirm(
      `确定删除「${item.name}」吗？文件条目的磁盘文件会一并清理。`,
      '删除学习条目',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    await deleteStudyItem(item.id)
    if (ownerNode && ownerNode.items) {
      ownerNode.items = ownerNode.items.filter((i) => i.id !== item.id)
    }
    if (viewingItem.value?.id === item.id) showItemView.value = false
    ElMessage.success('已删除')
  } catch (error) {
    if (error !== 'cancel') ElMessage.error(error.response?.data?.detail || '删除失败')
  }
}

// 在树上定位条目挂载的节点（任意层），删除后同步移除
const findOwnerNode = (ownerType, ownerId) => {
  for (const disc of disciplines.value) {
    if (ownerType === 'discipline' && disc.id === ownerId) return disc
    for (const subject of disc.subjects) {
      if (ownerType === 'subject' && subject.id === ownerId) return subject
      for (const chapter of subject.chapters) {
        if (ownerType === 'chapter' && chapter.id === ownerId) return chapter
        for (const section of chapter.sections) {
          if (ownerType === 'section' && section.id === ownerId) return section
        }
      }
    }
  }
  return null
}

const removeItemFromView = () => {
  const item = viewingItem.value
  if (!item) return
  removeItem(findOwnerNode(item.owner_type, item.owner_id), item)
}

// ---------- 删除：学科 / 章节 / 小节 ----------
const removeDiscipline = (disc) => {
  ElMessageBox.confirm(
    `删除学科「${disc.name}」会同时删掉它下面所有科目、章节、小节、知识点和题目，确定吗？`,
    '删除学科',
    { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
  ).then(async () => {
    try {
      await deleteDiscipline(disc.id)
      disciplines.value = disciplines.value.filter((d) => d.id !== disc.id)
      if (activeSubject.value && disc.subjects.some((s) => s.id === activeSubject.value.id)) {
        activeChapter.value = null
        activeSubject.value = null
      }
      ElMessage.success('学科已删除')
    } catch (error) {
      ElMessage.error(error.response?.data?.detail || '删除学科失败')
    }
  }).catch(() => {})
}

const removeChapter = async (subject, chapter) => {
  try {
    await ElMessageBox.confirm(
      `删除章节「${chapter.name}」会同时删掉它下面的小节、知识点、母题和变题，确定吗？`,
      '删除章节',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    const res = await deleteChapter(chapter.id)
    const removed = res.data?.deletedProblems
    ElMessage.success(`章节已删除${removed ? `，清理了 ${removed} 道母题` : ''}`)
    await refreshSubjectChapters(subject)
    if (activeChapter.value?.id === chapter.id) {
      activeChapter.value = null
      activeSubject.value = null
    }
  } catch (error) {
    if (error !== 'cancel') ElMessage.error(error.response?.data?.detail || '删除章节失败')
  }
}

const removeSection = async (subject, chapter, section) => {
  try {
    await ElMessageBox.confirm(
      `删除小节「${section.name}」会同时删掉它下面的知识点、母题和变题，确定吗？`,
      '删除小节',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    const res = await deleteSection(section.id)
    const removed = res.data?.deletedProblems
    ElMessage.success(`小节已删除${removed ? `，清理了 ${removed} 道母题` : ''}`)
    await refreshChapterSections(subject, chapter)
    if (activeChapter.value?.id === chapter.id) {
      await loadChapterProblems(chapter)
    }
  } catch (error) {
    if (error !== 'cancel') ElMessage.error(error.response?.data?.detail || '删除小节失败')
  }
}

// ---------- 删除科目 ----------
const removeSubject = (subject) => {
  ElMessageBox.confirm(
    `确定要删除科目「${subject.name}」吗？`,
    '删除科目',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      await deleteSubject(subject.id)
      for (const disc of disciplines.value) {
        disc.subjects = disc.subjects.filter((s) => s.id !== subject.id)
      }
      if (activeSubject.value?.id === subject.id) {
        activeChapter.value = null
        activeSubject.value = null
      }
      ElMessage.success('科目已删除')
    } catch (error) {
      ElMessage.error(error.response?.data?.detail || '删除科目失败，请稍后重试')
    }
  }).catch(() => {})
}

// ---------- 管理知识点 ----------
const manageKps = () => {
  if (!activeChapter.value) return
  router.push(`/chapters/${activeChapter.value.id}`)
}

// 从首页右侧栏 / 归档卡跳转过来时，自动打开对应层级的笔记抽屉并定位到具体笔记
const applyDeepLink = async () => {
  const notes = route.query.notes
  if (!notes || typeof notes !== 'string') return
  const idx = notes.indexOf(':')
  if (idx < 0) return
  const ownerType = notes.slice(0, idx)
  const ownerId = notes.slice(idx + 1)
  if (!ownerId || !['discipline', 'subject'].includes(ownerType)) return

  let node = null
  if (ownerType === 'discipline') {
    node = disciplines.value.find((d) => d.id === ownerId)
  } else {
    for (const d of disciplines.value) {
      const s = d.subjects.find((x) => x.id === ownerId)
      if (s) { node = s; break }
    }
  }
  if (!node) return

  await openNotes(ownerType, node, node.name)

  const openId = route.query.open
  if (openId && node.items && node.items.length) {
    const item = node.items.find((it) => it.id === openId)
    if (item) openItem(item)
  }
}

onMounted(async () => {
  await loadTree()
  loadProgress()
  await applyDeepLink()
})
</script>

<style scoped>
.workbench {
  display: grid;
  grid-template-columns: 262px minmax(0, 1fr);
  height: calc(100vh - 56px - 26px);
}

/* ---------- 左侧树 ---------- */
.tree-side {
  border-right: 1px solid var(--sf-line);
  background: rgba(124, 92, 196, 0.02);
  overflow: hidden;
  display: flex;
  flex-direction: column;
  position: relative;
}

/* 拖拽调宽手柄：贴在侧栏右缘 */
.side-resizer {
  position: absolute;
  top: 0;
  right: -3px;
  width: 7px;
  height: 100%;
  cursor: col-resize;
  z-index: 10;
  transition: background 0.15s;
}
.side-resizer:hover,
.tree-side.resizing .side-resizer {
  background: var(--sf-mint-soft);
  border-right: 2px solid var(--sf-mint);
}

.tree-scroll {
  flex: 1;
  overflow: auto;
  padding: 10px 10px 8px;
}

.tree-root {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 7px 8px;
  border-radius: 8px;
  cursor: pointer;
  color: var(--sf-text);
  font-size: 13.5px;
  font-weight: 600;
}

.tree-root:hover { background: rgba(124, 92, 196, 0.05); }

.root-caret {
  color: var(--sf-text-muted);
  font-size: 10px;
  transition: transform 0.18s;
}
.root-caret.closed { transform: rotate(-90deg); }

.root-sub {
  padding: 2px 8px 6px 36px;
  font-size: 11.5px;
  color: #566070;
}

.badge {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--sf-mint);
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
  border-radius: 5px;
  padding: 1px 6px;
}

.tree-row {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 6px 8px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: var(--sf-text-dim);
  transition: background 0.14s, color 0.14s;
  user-select: none;
}

.tree-row:hover { background: rgba(124, 92, 196, 0.05); color: var(--sf-text); }

.discipline-row { margin-top: 2px; color: var(--sf-text); font-weight: 500; }

.subject-row { margin-top: 2px; }

.chapter-row {
  padding-left: 24px;
}

.section-row {
  padding-left: 40px;
}

.chapter-row.active {
  background: var(--sf-mint-soft);
  color: var(--sf-text);
  box-shadow: inset 3px 0 0 var(--sf-mint);
}

.file-row { padding-left: 58px; }

.file-row.empty { cursor: default; opacity: 0.7; }
.file-row.empty:hover { background: none; color: var(--sf-text-muted); }

.caret {
  color: var(--sf-text-muted);
  font-size: 10px;
  width: 10px;
  flex: none;
  transition: transform 0.18s;
}
.caret.closed { transform: rotate(-90deg); }

.node-icon {
  display: grid;
  place-items: center;
  width: 16px;
  flex: none;
}

.tree-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-name { font-size: 12.5px; color: var(--sf-text-muted); }
.file-row:hover .file-name { color: var(--sf-mint); }

.count {
  margin-left: auto;
  font-size: 11px;
  color: var(--sf-text-muted);
  font-variant-numeric: tabular-nums;
}

.tree-sep {
  margin: 10px 8px;
  border-top: 1px solid var(--sf-line);
}

.foot-row { color: var(--sf-text-muted); font-size: 12.5px; }
.foot-row:hover { color: var(--sf-text-dim); }

/* ---------- 右侧列表 ---------- */
.list-side {
  overflow: auto;
  padding: 18px 26px 40px;
}

.crumb {
  font-size: 12.5px;
  color: var(--sf-text-muted);
  margin-bottom: 10px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.chapter-title {
  margin: 0 0 6px;
  font-size: 21px;
  font-weight: 700;
  color: var(--sf-text);
}

.chapter-meta {
  font-size: 13px;
  color: var(--sf-text-muted);
}

.chapter-meta b { color: var(--sf-mint); font-weight: 600; }

.progress-line {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
  max-width: 460px;
}

.progress-track {
  flex: 1;
  height: 6px;
  border-radius: 99px;
  background: rgba(124, 92, 196, 0.09);
  overflow: hidden;
}

.progress-track i {
  display: block;
  height: 100%;
  border-radius: 99px;
  background: linear-gradient(90deg, rgba(124, 92, 196, 0.45), var(--sf-mint));
  box-shadow: 0 0 8px rgba(124, 92, 196, 0.4);
  transition: width 0.4s ease;
}

.progress-text { font-size: 12px; color: var(--sf-text-muted); white-space: nowrap; }

.gen-btn {
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
  color: var(--sf-mint);
  font-weight: 600;
}
.gen-btn:hover {
  background: rgba(124, 92, 196, 0.22);
  color: var(--sf-mint);
  border-color: var(--sf-mint);
}

.filter-tabs {
  display: flex;
  gap: 8px;
  margin: 16px 0;
}

.chip {
  padding: 5px 14px;
  border-radius: 99px;
  border: 1px solid var(--sf-line);
  background: rgba(124, 92, 196, 0.04);
  color: var(--sf-text-muted);
  font-size: 13px;
  cursor: pointer;
  transition: 0.16s;
}

.chip:hover { color: var(--sf-text); border-color: var(--sf-mint-line); }

.chip.on {
  background: var(--sf-mint-soft);
  border-color: var(--sf-mint);
  color: var(--sf-mint);
  box-shadow: var(--sf-mint-glow);
}

/* ---------- 题目卡片 ---------- */
.cards {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.q-card {
  background: var(--sf-glass);
  backdrop-filter: var(--sf-glass-blur);
  -webkit-backdrop-filter: var(--sf-glass-blur);
  border: 1px solid var(--sf-line);
  border-radius: var(--sf-radius);
  padding: 16px 18px;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.q-card:hover {
  transform: translateY(-3px);
  border-color: var(--sf-mint-line);
  box-shadow: 0 14px 30px rgba(90, 68, 150, 0.16), var(--sf-mint-glow);
}

.q-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.q-no {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  font-size: 13px;
  font-weight: 700;
  color: var(--sf-mint);
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
}

.tag {
  font-size: 11.5px;
  padding: 2px 9px;
  border-radius: 6px;
  color: var(--sf-mint);
  background: var(--sf-mint-soft);
  border: 1px solid var(--sf-mint-line);
}

.tag.diff {
  color: #E8B45A;
  background: rgba(232, 180, 90, 0.12);
  border-color: rgba(232, 180, 90, 0.35);
}

.tag.plain {
  color: var(--sf-text-muted);
  background: rgba(124, 92, 196, 0.05);
  border-color: var(--sf-line);
}

.q-status {
  margin-left: auto;
  font-size: 12px;
  color: var(--sf-text-muted);
}

.q-status.done { color: var(--sf-mint); }

.q-title {
  margin: 0 0 12px;
  font-size: 15.5px;
  font-weight: 600;
  color: var(--sf-text);
  line-height: 1.6;
}

.q-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  border-top: 1px dashed var(--sf-line);
}

.q-meta { font-size: 12.5px; color: var(--sf-text-muted); }

.empty-box {
  padding: 46px 20px;
  text-align: center;
  color: var(--sf-text-muted);
  border: 1px dashed var(--sf-line);
  border-radius: var(--sf-radius);
}

.add-btn {
  flex: none;
  width: 20px;
  height: 20px;
  margin-left: 8px;
  border-radius: 5px;
  border: 1px solid var(--sf-mint-line);
  background: var(--sf-mint-soft);
  color: var(--sf-mint);
  font-size: 15px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: 0.15s;
}
.add-btn:hover { background: var(--sf-mint); color: var(--sf-on-mint); }

.ch-add { margin-left: auto; }
.disc-add { margin-left: auto; }
.sec-add { margin-left: auto; }

.del-btn {
  flex: none;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  margin-left: 8px;
  border-radius: 5px;
  border: 1px solid transparent;
  background: transparent;
  color: #8B93A1;
  cursor: pointer;
  opacity: 0;
  transition: 0.15s;
}
.tree-row:hover .del-btn { opacity: 1; }
.del-btn:hover {
  color: #F56C6C;
  border-color: rgba(245, 108, 108, 0.4);
  background: rgba(245, 108, 108, 0.12);
}
.ml-auto { margin-left: auto; }

/* 快速建档按钮：琥珀色闪电 */
.quick-btn {
  flex: none;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  margin-left: auto;
  border: 1px solid rgba(232, 180, 90, 0.35);
  border-radius: 5px;
  background: rgba(232, 180, 90, 0.08);
  color: #E8B45A;
  font-size: 12px;
  cursor: pointer;
  transition: 0.15s;
}
.quick-btn:hover {
  background: rgba(232, 180, 90, 0.18);
  border-color: rgba(232, 180, 90, 0.6);
}

/* 学习条目按钮：与小节行的编辑/删除按钮一致，悬停才显示 */
.item-add {
  opacity: 0;
  transition: 0.15s;
}
.tree-row:hover .item-add { opacity: 1; }

.item-row .del-btn { margin-left: auto; }

/* 文本类文件在线预览 */
.text-file-view {
  max-height: 60vh;
  overflow: auto;
  padding: 14px 16px;
  border: 1px solid var(--sf-line);
  border-radius: 6px;
  background: #fff;
}
.text-file-pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 13px;
  line-height: 1.7;
  color: #303133;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}
.file-meta {
  margin-top: 8px;
  font-size: 12px;
  color: var(--sf-text-muted);
}

.home { height: 100%; overflow-y: auto; padding: 24px 28px 40px; }
.home-bar { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 22px; }
.home-bar-left { display: flex; align-items: baseline; gap: 14px; }
.home-title { font-size: 22px; font-weight: 600; color: var(--sf-text); margin: 0; }
.home-sub { font-size: 13px; color: var(--sf-text-muted); }
.home-bar-right { display: flex; gap: 10px; }
.disc-sec { margin-bottom: 26px; }
.disc-head { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid var(--sf-line); }
.disc-name { font-size: 17px; font-weight: 600; color: var(--sf-mint); }
.disc-meta { font-size: 12px; color: var(--sf-text-muted); }
.disc-note-btn {
  margin-left: 2px;
  border: 1px solid var(--sf-violet-line);
  border-radius: 7px;
  padding: 2px 12px;
  background: var(--sf-glass);
  color: var(--sf-violet);
  font-size: 12.5px;
}
.disc-note-btn:hover {
  border-color: var(--sf-violet);
  background: var(--sf-violet-soft);
  color: var(--sf-violet);
}
.subj-sec { margin-bottom: 18px; }
.subj-head { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.subj-name { font-size: 14px; font-weight: 500; color: var(--sf-text); }
.subj-meta { font-size: 12px; color: var(--sf-text-muted); }
.ch-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 12px; }
.ch-card { background: var(--sf-glass); backdrop-filter: var(--sf-glass-blur); -webkit-backdrop-filter: var(--sf-glass-blur); border: 1px solid var(--sf-line); border-radius: 10px; padding: 14px; cursor: pointer; transition: border-color .15s, transform .15s; }
.ch-card:hover { border-color: var(--sf-mint-line); transform: translateY(-2px); }
.ch-card-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.ch-name { font-size: 14px; font-weight: 600; color: var(--sf-text); margin: 0 0 8px; line-height: 1.4; }
.ch-badge { flex: none; font-size: 11px; color: var(--sf-mint); background: var(--sf-mint-soft); border: 1px solid var(--sf-mint-line); border-radius: 12px; padding: 1px 8px; }
.ch-metrics { display: flex; justify-content: space-between; font-size: 12px; color: var(--sf-text-muted); margin-bottom: 8px; }
.ch-metrics b { color: var(--sf-text-dim); font-weight: 600; }
.ch-bar { height: 6px; border-radius: 3px; background: var(--sf-line); overflow: hidden; }
.ch-bar i { display: block; height: 100%; background: var(--sf-mint); }
.ch-mastery { font-size: 11px; color: var(--sf-text-muted); margin-top: 5px; }
.ch-card-foot { display: flex; gap: 8px; margin-top: 12px; }
.ch-card-foot .el-button { flex: 1; margin: 0; }
.ch-empty { font-size: 13px; color: var(--sf-text-muted); padding: 16px; border: 1px dashed var(--sf-line); border-radius: 10px; }
.detail-bar { display: flex; align-items: center; gap: 12px; margin-bottom: 18px; }
.detail-crumb { font-size: 13px; color: var(--sf-text-dim); }
.detail-bar-right { margin-left: auto; display: flex; gap: 8px; }
.detail-head { margin-bottom: 16px; }
.detail-head h2 { font-size: 18px; font-weight: 600; color: var(--sf-text); margin: 0 0 6px; }
.detail-meta { font-size: 13px; color: var(--sf-text-muted); }
.mg-root { display: flex; flex-direction: column; gap: 4px; }
.mg-new-root { margin-bottom: 10px; }
.mg-disc { margin-bottom: 10px; }
.mg-subj { padding-left: 14px; }
.mg-ch { padding-left: 14px; }
.mg-sec { padding-left: 14px; display: flex; align-items: center; gap: 6px; }
.mg-row { display: flex; align-items: center; gap: 4px; padding: 4px 0; }
.mg-label { flex: 1; font-size: 13px; color: var(--sf-text-dim); }
.mg-click { cursor: pointer; }
.mg-row .el-button { padding: 4px 6px; margin: 0; }
.notes-top { margin-bottom: 14px; }
.notes-list { display: flex; flex-direction: column; gap: 6px; }
.note-item { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 1px solid var(--sf-line); border-radius: 8px; cursor: pointer; }
.note-item:hover { border-color: var(--sf-mint-line); }
.note-dot { width: 8px; height: 8px; border-radius: 2px; flex: none; }
.note-name { flex: 1; font-size: 13px; color: var(--sf-text); }
.filter-tabs { display: flex; gap: 8px; margin-bottom: 16px; }
.filter-tabs .chip { background: var(--sf-panel); border: 1px solid var(--sf-line); color: var(--sf-text-dim); border-radius: 16px; padding: 5px 16px; font-size: 13px; cursor: pointer; }
.filter-tabs .chip.on { background: var(--sf-mint-soft); border-color: var(--sf-mint-line); color: var(--sf-mint); }
.cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 12px; }
.q-card { background: var(--sf-panel); border: 1px solid var(--sf-line); border-radius: 10px; padding: 14px; }
.q-card:hover { border-color: var(--sf-mint-line); }
.q-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.q-no { font-size: 12px; color: var(--sf-text-muted); font-family: monospace; }
.tag { font-size: 11px; padding: 1px 8px; border-radius: 10px; border: 1px solid var(--sf-line); color: var(--sf-text-muted); }
.tag.diff { color: #E8B45A; }
.tag.plain { color: var(--sf-mint); background: var(--sf-mint-soft); border-color: var(--sf-mint-line); }
.q-status { margin-left: auto; font-size: 11px; color: var(--sf-text-muted); }
.q-status.done { color: var(--sf-mint); }
.q-title { font-size: 14px; font-weight: 500; color: var(--sf-text); margin: 10px 0; }
.q-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.q-meta { font-size: 12px; color: var(--sf-text-muted); }
.q-kp { font-size: 12px; color: var(--sf-mint); background: var(--sf-mint-soft); border: 1px solid var(--sf-mint-line); border-radius: 999px; padding: 3px 10px; white-space: nowrap; }
.empty-box { padding: 40px; text-align: center; color: var(--sf-text-muted); font-size: 13px; border: 1px dashed var(--sf-line); border-radius: 10px; }
</style>
