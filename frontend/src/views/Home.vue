<template>
  <div class="home">
    <div class="home-grid">
      <!-- ============ 对话归档 ============ -->
      <section class="chat-card">
        <header class="chat-head">
          <div class="chat-id">
            <button class="avatar-wrap" title="点击更换头像" @click="pickAvatar">
              <img :src="avatarSrc" class="chat-avatar" alt="心月狐" />
              <span class="avatar-mask">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" />
                  <circle cx="12" cy="13" r="4" />
                </svg>
                <em>换</em>
              </span>
              <span v-if="hasCustomAvatar" class="avatar-reset" title="恢复默认头像" @click.stop="onResetAvatar">×</span>
            </button>
            <div class="chat-id-text">
              <h1 class="chat-title">心月狐 · 对话归档</h1>
              <p class="chat-sub">说一句话，我来归档</p>
            </div>
          </div>
          <div class="chat-tools">
            <div class="mode-switch">
              <button :class="['mode-opt', { on: mode === 'strict' }]" @click="setMode('strict')">严格</button>
              <button :class="['mode-opt', { on: mode === 'loose' }]" @click="setMode('loose')">宽松</button>
            </div>
            <button class="icon-btn" title="清空对话" @click="clearChat">清空</button>
          </div>
        </header>

        <div ref="listRef" class="msg-list">
          <div v-for="m in messages" :key="m.id" :class="['msg', 'msg-' + m.role]">
            <template v-if="m.role === 'assistant'">
              <span class="msg-avatar"><img :src="avatarSrc" alt="" /></span>
              <div class="msg-body">
                <div class="bubble">
                  <span v-if="m.typing" class="typing"><i></i><i></i><i></i></span>
                  <template v-else>{{ m.text }}</template>
                </div>

                <div v-if="m.suggestCreate" class="suggest-row">
                  <button class="btn-primary" @click="offerCreateDiscipline(m.suggestCreate)">
                    新建学科「{{ m.suggestCreate }}」
                  </button>
                </div>

                <div v-if="m.archive" class="arc" :class="'is-' + m.archive.status">
                  <!-- 录题预览卡 -->
                  <template v-if="isProblem(m.archive)">
                    <div class="arc-top">
                      <span class="arc-tag">录题预览</span>
                      <span class="arc-kind">{{ questionTypeLabel(m.archive.questionType) }} · 难度{{ m.archive.difficulty }}</span>
                    </div>
                    <div class="arc-path">归属：{{ m.archive.pathLabel }}（可在题库调整）</div>
                    <div class="arc-title">{{ m.archive.title }}</div>
                    <p class="arc-content">{{ m.archive.content }}</p>
                    <ul v-if="parseOptions(m.archive.options).length" class="arc-options">
                      <li v-for="(op, oi) in parseOptions(m.archive.options)" :key="oi">{{ op }}</li>
                    </ul>
                    <div class="arc-answer">答案：<b>{{ m.archive.answer || '未提取' }}</b></div>
                    <div v-if="m.archive.explanation" class="arc-content arc-exp">{{ m.archive.explanation }}</div>
                    <div v-if="m.archive.sourceOk === 'warn'" class="arc-warn">
                      提示：题干未能在你的原文中完整匹配，请确认内容无误后再写入
                    </div>

                    <div v-if="m.archive.status === 'pending'" class="arc-actions">
                      <button class="btn-primary" :disabled="m.archive.busy" @click="confirmArchive(m)">
                        {{ m.archive.busy ? '写入中…' : '确认录入题库' }}
                      </button>
                      <button class="btn-ghost" @click="cancelArchive(m)">取消</button>
                    </div>
                    <div v-else-if="m.archive.status === 'done'" class="arc-done">
                      <span>已录入题库</span>
                      <button class="link-btn" @click="openTarget(m.archive)">去查看</button>
                      <button class="link-btn" @click="undoArchive(m)">撤销</button>
                    </div>
                    <div v-else-if="m.archive.status === 'error'" class="arc-err">{{ m.archive.error }}</div>
                    <div v-else class="arc-done arc-muted">已取消，没有写入任何内容</div>
                  </template>

                  <!-- 归档 / 建学科预览卡 -->
                  <template v-else>
                    <div class="arc-top">
                      <span class="arc-tag">{{ m.archive.needCreate ? '将新建学科' : '归档预览' }}</span>
                      <span class="arc-kind">{{ m.archive.createOnly ? '学科' : '自由笔记' }}</span>
                    </div>
                    <div class="arc-path">{{ m.archive.pathLabel }}</div>
                    <div class="arc-title">{{ m.archive.title }}</div>
                    <p class="arc-content">{{ m.archive.content }}</p>

                    <div v-if="m.archive.status === 'pending'" class="arc-actions">
                      <button class="btn-primary" :disabled="m.archive.busy" @click="confirmArchive(m)">
                        {{ m.archive.busy ? '写入中…' : '确认写入' }}
                      </button>
                      <button class="btn-ghost" @click="cancelArchive(m)">取消</button>
                    </div>
                    <div v-else-if="m.archive.status === 'done'" class="arc-done">
                      <span>{{ m.archive.createOnly ? '学科已创建' : '已写入 1 条笔记' }}</span>
                      <button class="link-btn" @click="openTarget(m.archive)">去查看</button>
                      <button v-if="!m.archive.createOnly" class="link-btn" @click="undoArchive(m)">撤销</button>
                    </div>
                    <div v-else-if="m.archive.status === 'error'" class="arc-err">{{ m.archive.error }}</div>
                    <div v-else class="arc-done arc-muted">已取消，没有写入任何内容</div>
                  </template>
                </div>
              </div>
            </template>
            <template v-else>
              <div class="bubble bubble-user">{{ m.text }}</div>
            </template>
          </div>

        </div>

        <footer class="composer">
          <div class="input-row">
            <textarea
              ref="textareaRef"
              v-model="input"
              rows="2"
              placeholder="说一句话归档，或粘贴一道题让我录入题库…（Enter 发送，Shift+Enter 换行）"
              @keydown.enter="onEnter"
            ></textarea>
            <button class="send-btn" :disabled="sending || !input.trim()" title="发送" @click="handleSend">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M4 12h13M12 6l6 6-6 6" />
              </svg>
            </button>
          </div>
        </footer>
      </section>

      <!-- ============ 知识结构 ============ -->
      <aside class="side-panel">
        <header class="side-head">
          <h2>知识结构</h2>
          <span class="side-count">{{ disciplines.length }} 个学科</span>
        </header>

        <div class="side-scroll">
          <div class="side-section">
            <div v-if="loading" class="side-skeleton">
              <div v-for="n in 5" :key="n" class="sk-line"></div>
            </div>
            <template v-else>
              <div v-for="d in disciplines" :key="d.id" class="disc-row" @click="goDiscipline(d)">
                <span class="disc-dot"></span>
                <span class="disc-name">{{ d.name }}</span>
                <span class="disc-count">{{ d.noteCount || 0 }}</span>
              </div>
              <div v-if="!disciplines.length" class="side-empty">还没有学科，去题库创建</div>
            </template>
          </div>

          <div class="side-divider"></div>
          <div class="side-label">最近归档</div>

          <div v-if="recent.length" class="recent-list">
            <div v-for="it in recent" :key="it.id" class="recent-item" @click="goNote(it)">
              <span class="recent-bar"></span>
              <div class="recent-text">
                <span class="recent-name">{{ it.name }}</span>
                <span class="recent-meta">笔记 · {{ it.discName }}</span>
              </div>
              <span class="recent-time">{{ fmtTime(it.created_at) }}</span>
            </div>
          </div>
          <div v-else-if="!loading" class="side-empty">还没有笔记，先记一条试试</div>
        </div>

        <footer class="side-foot">对话归档后自动刷新</footer>
      </aside>
    </div>

    <input ref="avatarInput" type="file" accept="image/*" class="file-hidden" @change="onAvatarPicked" />
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAvatar } from '../composables/useAvatar'
import {
  getDisciplines,
  getSubjects,
  getStudyItems,
  createStudyItemText,
  deleteStudyItem,
  createDiscipline,
  deleteProblem,
  archiveChat,
  commitProblemAgent
} from '../api'

const router = useRouter()

/* ---------------- 头像（可自定义，全站同步） ---------------- */
const { avatarSrc, hasCustomAvatar, setAvatar, resetAvatar } = useAvatar()
const avatarInput = ref(null)

const pickAvatar = () => avatarInput.value && avatarInput.value.click()

const onAvatarPicked = async (e) => {
  const file = e.target.files && e.target.files[0]
  e.target.value = '' // 允许重复选择同一张图
  if (!file) return
  try {
    await setAvatar(file)
    ElMessage.success('头像已更新')
  } catch (err) {
    ElMessage.error(err.message || '头像更新失败')
  }
}

const onResetAvatar = () => {
  resetAvatar()
  ElMessage.success('已恢复默认头像')
}

/* ---------------- 知识结构数据 ---------------- */
const disciplines = ref([])
const loading = ref(true)

const loadOutline = async () => {
  try {
    const [dRes, sRes] = await Promise.all([getDisciplines(), getSubjects()])
    const byDisc = new Map()
    const list = (dRes.data || []).map((d) => {
      const node = { id: d.id, name: d.name, noteCount: 0, subjects: [] }
      byDisc.set(d.id, node)
      return node
    })
    for (const s of sRes.data || []) {
      const parent = byDisc.get(s.discipline_id)
      if (parent) parent.subjects.push({ id: s.id, name: s.name })
    }
    disciplines.value = list
  } catch (e) {
    ElMessage.error('知识结构加载失败，请刷新重试')
  } finally {
    loading.value = false
  }
}

/* ---------------- 最近归档 ---------------- */
const recent = ref([])

const loadRecent = async () => {
  if (!disciplines.value.length) { recent.value = []; return }
  const results = await Promise.all(
    disciplines.value.map(async (d) => {
      try {
        const res = await getStudyItems({ owner_type: 'discipline', owner_id: d.id })
        const items = (res.data || []).filter((x) => x.type === 'text' || x.content)
        d.noteCount = items.length
        return items.map((x) => ({ ...x, discId: d.id, discName: d.name }))
      } catch (e) {
        return []
      }
    })
  )
  recent.value = results
    .flat()
    .filter((x) => x.name && (x.type === 'text' || x.content))
    .sort((a, b) => new Date(b.created_at || 0) - new Date(a.created_at || 0))
    .slice(0, 6)
}

const fmtTime = (val) => {
  if (!val) return ''
  const t = new Date(val).getTime()
  if (Number.isNaN(t)) return ''
  const diff = Date.now() - t
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return `${Math.floor(diff / 60000)} 分钟前`
  if (diff < 86400000) return `${Math.floor(diff / 3600000)} 小时前`
  return `${Math.floor(diff / 86400000)} 天前`
}

/* ---------------- 归档模式 ---------------- */
const MODE_KEY = 'sf_archive_mode'
const mode = ref(localStorage.getItem(MODE_KEY) === 'loose' ? 'loose' : 'strict')
const setMode = (val) => {
  mode.value = val
  localStorage.setItem(MODE_KEY, val)
}

/* ---------------- 对话 ---------------- */
let uid = 0
const messages = ref([])
const input = ref('')
const sending = ref(false)
const listRef = ref(null)
const textareaRef = ref(null)

const userName = localStorage.getItem('username') || ''

const scrollBottom = async () => {
  await nextTick()
  const el = listRef.value
  if (el) el.scrollTop = el.scrollHeight
}

const pushAssistant = (text, extra = {}) => {
  const msg = { id: ++uid, role: 'assistant', text, ...extra }
  messages.value.push(msg)
  scrollBottom()
  return msg
}

const onEnter = (e) => {
  if (e.isComposing) return
  e.preventDefault()
  handleSend()
}

const clearChat = () => {
  messages.value = []
  greet()
}

const greet = () => {
  pushAssistant(
    userName
      ? `${userName}，我在。有灵感直接说，比如「记到感悟记录下：……」，我帮你归档。`
      : '有灵感直接说，比如「记到感悟记录下：……」，我帮你归档。'
  )
}

/* ---------------- 灵感 Agent（LLM 意图识别 + 工具调用） ----------------
   意图解析、目标消歧全部交给后端 Agent；前端只负责渲染结构化预览并在
   用户确认后调用既有 CRUD 写入。前端不再用正则猜意图。 */

const toArchiveView = (a = {}) => ({
  type: a.type || 'archive_note',
  targetType: a.owner_type || 'discipline',
  targetId: a.owner_id || '',
  targetName: a.target_name || '',
  pathLabel: a.path_label || a.target_name || '',
  needCreate: !!a.need_create,
  createOnly: !!a.create_only,
  trigger: a.trigger || 'explicit',
  confidence: typeof a.confidence === 'number' ? a.confidence : 0.8,
  title: a.title || '未命名笔记',
  content: a.content || '',
  // 录题字段
  questionType: a.question_type || 'single',
  options: a.options || '[]',
  answer: a.answer || '',
  explanation: a.explanation || '',
  difficulty: typeof a.difficulty === 'number' ? a.difficulty : 3,
  sourceOk: a.source_ok || 'ok',
  status: 'pending',
  busy: false,
  itemId: '',
  error: ''
})

const isProblem = (a) => !!a && a.type === 'create_problem'

// 把选项 JSON 字符串安全地转成展示数组
const parseOptions = (raw) => {
  try {
    const arr = JSON.parse(raw || '[]')
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

const questionTypeLabel = (t) => ({
  single: '单选题', multiple: '多选题', judge: '判断题',
  blank: '填空题', short: '简答题'
}[t] || '题目')

/* ---------------- 发送 ---------------- */
const handleSend = async () => {
  const text = input.value.trim()
  if (!text || sending.value) return
  input.value = ''

  const conv = messages.value.filter(
    (m) => (m.role === 'user' || m.role === 'assistant') && m.text && !m.typing
  )
  const history = conv.slice(0, -1).slice(-12).map((m) => ({ role: m.role, content: m.text }))

  messages.value.push({ id: ++uid, role: 'user', text })
  scrollBottom()
  sending.value = true
  const typing = pushAssistant('', { typing: true })

  try {
    const res = await archiveChat(text, mode.value, history)
    const data = res.data || {}
    typing.typing = false
    typing.text = data.reply || '我先记下了。'
    const actions = Array.isArray(data.actions) ? data.actions : []
    actions.forEach((a, idx) => {
      const archive = toArchiveView(a)
      if (idx === 0) typing.archive = archive
      else pushAssistant('', { archive })
    })
  } catch (e) {
    typing.typing = false
    typing.text = 'AI 服务暂时没连上，请稍后重试。你也可以到题库手动维护标题和内容。'
  } finally {
    sending.value = false
    scrollBottom()
  }
}

const offerCreateDiscipline = (name) => {
  if (!name) {
    pushAssistant('要新建的学科叫什么？比如「新建学科 机器学习」。')
    return
  }
  const exists = disciplines.value.find((d) => d.name === name)
  if (exists) {
    pushAssistant(`「${name}」已经存在了，可以直接往里记笔记。`)
    return
  }
  pushAssistant(`确认要新建学科「${name}」吗？`, {
    archive: {
      targetType: 'discipline',
      targetId: '',
      targetName: name,
      pathLabel: name,
      needCreate: true,
      createOnly: true,
      title: '新建学科',
      content: `创建学科「${name}」`,
      status: 'pending',
      busy: false,
      itemId: '',
      error: ''
    }
  })
}

/* ---------------- 写入 / 撤销 ---------------- */
const confirmArchive = async (msg) => {
  const a = msg.archive
  if (!a || a.status !== 'pending' || a.busy) return
  a.busy = true
  try {
    // 录题：写全字段；撤销走 deleteProblem
    if (isProblem(a)) {
      const res = await commitProblemAgent({
        title: a.title,
        content: a.content,
        question_type: a.questionType,
        options: a.options,
        answer: a.answer,
        explanation: a.explanation,
        difficulty: a.difficulty,
        knowledge_point_id: a.targetId || ''
      })
      a.itemId = res.data?.id || ''
      a.status = 'done'
      ElMessage.success('已录入题库，可点「撤销」撤回')
      return
    }

    if (a.createOnly) {
      await createDiscipline({ name: a.targetName })
      a.status = 'done'
      a.pathLabel = a.targetName
      ElMessage.success('学科已创建')
      await loadOutline()
      await loadRecent()
      return
    }

    let ownerType = a.targetType
    let ownerId = a.targetId

    if (a.needCreate) {
      const created = await createDiscipline({ name: a.targetName })
      ownerType = 'discipline'
      ownerId = created.data.id
      a.pathLabel = a.targetName
      await loadOutline()
    }

    const res = await createStudyItemText({
      name: a.title,
      owner_type: ownerType,
      owner_id: ownerId,
      content: a.content
    })
    a.itemId = res.data?.id || ''
    a.status = 'done'
    ElMessage.success('已归档')
    await loadRecent()
  } catch (e) {
    a.status = 'error'
    a.error = e.response?.data?.message || '写入失败，请稍后重试'
    ElMessage.error(a.error)
  } finally {
    a.busy = false
    scrollBottom()
  }
}

const cancelArchive = (msg) => {
  if (msg.archive) msg.archive.status = 'cancelled'
}

const undoArchive = async (msg) => {
  const a = msg.archive
  if (!a?.itemId) { a.status = 'cancelled'; return }
  try {
    if (isProblem(a)) await deleteProblem(a.itemId)
    else await deleteStudyItem(a.itemId)
    a.status = 'cancelled'
    ElMessage.success('已撤销')
    await loadRecent()
  } catch (e) {
    ElMessage.error('撤销失败，可到题库里手动删除')
  }
}

// 直接定位到对应的笔记 / 学科，而不是只跳到题库首页
const openTarget = (a) => {
  if (!a) return router.push('/subjects')
  // 题目：跳到归属知识点的题目列表
  if (isProblem(a)) {
    if (a.targetId) return router.push(`/knowledge-points/${a.targetId}`)
    return router.push('/subjects')
  }
  const query = { notes: `${a.targetType || 'discipline'}:${a.targetId || ''}` }
  if (a.itemId) query.open = a.itemId
  router.push({ path: '/subjects', query })
}

const goDiscipline = (d) => router.push({ path: '/subjects', query: { notes: `discipline:${d.id}` } })

const goNote = (it) => router.push({
  path: '/subjects',
  query: { notes: `discipline:${it.discId}`, open: it.id }
})

/* ---------------- 生命周期 ---------------- */
onMounted(async () => {
  greet()
  await loadOutline()
  await loadRecent()
})
</script>

<style scoped>
.home {
  position: relative;
  height: 100%;
  box-sizing: border-box;
  overflow: hidden;
  padding: 16px 18px 12px;
  background-color: var(--sf-bg);
  /* 左侧留白给对话，右侧留出人物 */
  background-image:
    linear-gradient(90deg,
      rgba(236, 231, 244, 0.84) 0%,
      rgba(236, 231, 244, 0.74) 45%,
      rgba(236, 231, 244, 0.48) 78%,
      rgba(236, 231, 244, 0.30) 100%),
    var(--sf-page-bg, url('../assets/hero-banner.jpg'));
  background-size: cover, cover;
  background-position: center, center top;
  background-attachment: fixed, fixed;
  background-repeat: no-repeat;
}

.home-grid {
  height: 100%;
  max-width: 1320px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 318px;
  gap: 16px;
}

/* ============ 对话卡片 ============ */
.chat-card {
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
  box-sizing: border-box;
  border-radius: 16px;
  /* 整块对话框背景图：叠浅色渐变保证文字可读，与首页同款图 */
  background-color: rgba(250, 248, 253, 0.42);
  background-image:
    linear-gradient(180deg, rgba(246, 242, 251, 0.86) 0%, rgba(246, 242, 251, 0.74) 100%),
    var(--sf-chat-bg, url('../assets/hero-banner.jpg'));
  background-size: cover;
  background-position: center, center top;
  background-attachment: local, local;
  background-repeat: no-repeat;
  backdrop-filter: blur(14px) saturate(1.04);
  -webkit-backdrop-filter: blur(14px) saturate(1.04);
  border: 1px solid rgba(255, 255, 255, 0.55);
  box-shadow: 0 10px 34px rgba(90, 68, 150, 0.10);
  overflow: hidden;
}

.chat-head {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  border-bottom: 1px solid rgba(219, 210, 234, 0.75);
}
.chat-id { display: flex; align-items: center; gap: 11px; min-width: 0; }

/* 可更换头像 */
.avatar-wrap {
  position: relative;
  width: 40px;
  height: 40px;
  padding: 0;
  border: 0;
  background: none;
  border-radius: 12px;
  flex: none;
  cursor: pointer;
  overflow: visible;
}
.chat-avatar {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  object-fit: cover;
  background: var(--sf-violet-soft);
  border: 1px solid var(--sf-violet-line);
  flex: none;
  display: block;
  transition: filter 0.18s, transform 0.18s;
}
.avatar-mask {
  position: absolute;
  inset: 0;
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  color: #fff;
  background: rgba(66, 44, 112, 0.62);
  opacity: 0;
  transition: opacity 0.18s;
  pointer-events: none;
}
.avatar-mask em {
  font-style: normal;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.5px;
}
.avatar-wrap:hover .avatar-mask { opacity: 1; }
.avatar-wrap:hover .chat-avatar { transform: scale(1.04); }
.avatar-reset {
  position: absolute;
  top: -6px;
  right: -6px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  line-height: 1;
  color: #fff;
  background: rgba(124, 92, 196, 0.92);
  border: 1px solid #fff;
  box-shadow: 0 1px 4px rgba(66, 44, 112, 0.3);
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.18s;
}
.avatar-wrap:hover .avatar-reset { opacity: 1; }
.file-hidden { display: none; }
.chat-id-text { min-width: 0; }
.chat-title {
  margin: 0;
  font-size: 16px;
  font-weight: 800;
  letter-spacing: 0.4px;
  color: var(--sf-violet-deep);
}
.chat-sub {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--sf-text-muted);
  font-weight: 600;
}

.chat-tools { display: flex; align-items: center; gap: 8px; flex: none; }
.mode-switch {
  display: flex;
  padding: 2px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.4);
  border: 1px solid var(--sf-line);
}
.mode-opt {
  border: none;
  background: transparent;
  color: var(--sf-text-muted);
  font-size: 12px;
  font-weight: 700;
  padding: 5px 11px;
  border-radius: 8px;
  cursor: pointer;
  transition: 0.16s;
}
.mode-opt.on {
  background: var(--sf-violet);
  color: #fff;
  box-shadow: 0 3px 10px rgba(124, 92, 196, 0.28);
}
.icon-btn {
  border: 1px solid var(--sf-line);
  background: rgba(255, 255, 255, 0.45);
  color: var(--sf-text-muted);
  font-size: 12px;
  font-weight: 700;
  padding: 6px 11px;
  border-radius: 9px;
  cursor: pointer;
  transition: 0.16s;
}
.icon-btn:hover { color: var(--sf-violet-deep); border-color: var(--sf-violet-line); }

/* ============ 消息区 ============ */
.msg-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 18px 8px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.msg-list::-webkit-scrollbar { width: 6px; }
.msg-list::-webkit-scrollbar-thumb { background: var(--sf-line-strong); border-radius: 3px; }

.msg { display: flex; gap: 10px; max-width: 100%; }
.msg-user { justify-content: flex-end; }
.msg-avatar {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 9px;
  overflow: hidden;
  background: var(--sf-violet-soft);
  border: 1px solid var(--sf-violet-line);
}
.msg-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }

.msg-body { min-width: 0; max-width: 78%; display: flex; flex-direction: column; gap: 8px; }
.bubble {
  padding: 10px 13px;
  border-radius: 12px;
  font-size: 13.5px;
  line-height: 1.65;
  font-weight: 600;
  color: var(--sf-text);
  background: rgba(250, 248, 253, 0.66);
  border: 1px solid rgba(255, 255, 255, 0.7);
  white-space: pre-wrap;
  word-break: break-word;
}
.bubble-user {
  padding: 10px 15px;
  background: rgba(124, 92, 196, 0.16);
  border: 1px solid var(--sf-violet-line);
  color: var(--sf-violet-deep);
  max-width: min(70%, 560px);
}

.suggest-row { margin-top: 8px; }

.typing { display: inline-flex; gap: 4px; align-items: center; height: 18px; }
.typing i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--sf-violet);
  opacity: 0.5;
  animation: dot 1.1s infinite ease-in-out;
}
.typing i:nth-child(2) { animation-delay: 0.15s; }
.typing i:nth-child(3) { animation-delay: 0.3s; }
@keyframes dot { 0%, 100% { transform: translateY(0); opacity: 0.35; } 50% { transform: translateY(-3px); opacity: 1; } }

/* ============ 归档预览卡 ============ */
.arc {
  border-radius: 12px;
  padding: 12px 14px;
  background: rgba(255, 255, 255, 0.54);
  border: 1px solid var(--sf-violet-line);
  box-shadow: 0 6px 18px rgba(90, 68, 150, 0.08);
}
.arc-top { display: flex; align-items: center; justify-content: space-between; margin-bottom: 7px; }
.arc-tag {
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.4px;
  color: var(--sf-violet-deep);
  background: var(--sf-violet-soft);
  border: 1px solid var(--sf-violet-line);
  border-radius: 6px;
  padding: 2px 7px;
}
.arc-kind { font-size: 11px; color: var(--sf-text-muted); font-weight: 600; }
.arc-path { font-size: 13.5px; font-weight: 800; color: var(--sf-text); }
.arc-title {
  margin-top: 5px;
  font-size: 13px;
  font-weight: 800;
  color: var(--sf-violet-deep);
}
.arc-content {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--sf-text-dim);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
/* 录题卡片：题干可完整展示，不折叠 */
.is-pending .arc-content.arc-exp { -webkit-line-clamp: 5; }
.arc-options {
  margin: 8px 0 0;
  padding: 8px 12px 8px 28px;
  background: rgba(124, 92, 196, 0.06);
  border-radius: 8px;
  list-style: decimal;
}
.arc-options li { font-size: 12.5px; line-height: 1.7; color: var(--sf-text-dim); }
.arc-answer {
  margin-top: 8px;
  font-size: 12.5px;
  color: var(--sf-text-dim);
}
.arc-answer b { color: #2e9e6b; font-weight: 800; }
.arc-warn {
  margin-top: 8px;
  font-size: 11.5px;
  line-height: 1.5;
  color: #b57a1f;
  background: rgba(224, 164, 48, 0.12);
  border: 1px solid rgba(224, 164, 48, 0.3);
  border-radius: 7px;
  padding: 6px 9px;
}
.arc-actions { display: flex; gap: 8px; margin-top: 11px; }
.btn-primary {
  border: none;
  border-radius: 8px;
  padding: 7px 16px;
  font-size: 12.5px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #7C5CC4, #A070CE);
  cursor: pointer;
  transition: 0.16s;
}
.btn-primary:hover { filter: brightness(1.06); transform: translateY(-1px); }
.btn-primary:disabled { opacity: 0.6; cursor: default; transform: none; }
.btn-ghost {
  border: 1px solid var(--sf-line);
  background: transparent;
  border-radius: 8px;
  padding: 7px 14px;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--sf-text-muted);
  cursor: pointer;
}
.btn-ghost:hover { border-color: var(--sf-violet-line); color: var(--sf-violet-deep); }
.arc-done {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 9px;
  font-size: 12px;
  font-weight: 700;
  color: var(--sf-lime);
}
.arc-muted { color: var(--sf-text-muted); font-weight: 600; }
.link-btn {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 12px;
  font-weight: 800;
  color: var(--sf-violet);
  cursor: pointer;
}
.link-btn:hover { text-decoration: underline; }
.arc-err { margin-top: 9px; font-size: 12px; font-weight: 700; color: var(--sf-red); }

/* ============ 输入区 ============ */
.composer {
  flex: none;
  padding: 10px 16px 14px;
  border-top: 1px solid rgba(219, 210, 234, 0.75);
}
.input-row { display: flex; align-items: flex-end; gap: 10px; }
.input-row textarea {
  flex: 1;
  resize: none;
  border: 1px solid var(--sf-line);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.40);
  padding: 10px 13px;
  font-size: 13.5px;
  line-height: 1.55;
  font-family: inherit;
  color: var(--sf-text);
  outline: none;
  transition: 0.16s;
  max-height: 120px;
}
.input-row textarea::placeholder { color: var(--sf-text-muted); }
.input-row textarea:focus {
  border-color: var(--sf-violet);
  background: rgba(255, 255, 255, 0.78);
  box-shadow: 0 0 0 3px rgba(124, 92, 196, 0.10);
}
.send-btn {
  flex: none;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border: none;
  border-radius: 12px;
  color: #fff;
  background: linear-gradient(135deg, #7C5CC4, #A070CE);
  box-shadow: 0 6px 16px rgba(124, 92, 196, 0.32);
  cursor: pointer;
  transition: 0.16s;
}
.send-btn:hover { transform: translateY(-2px); }
.send-btn:disabled { opacity: 0.45; cursor: default; transform: none; box-shadow: none; }

/* ============ 右侧结构面板 ============ */
.side-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
  box-sizing: border-box;
  border-radius: 16px;
  background: rgba(250, 248, 253, 0.28);
  backdrop-filter: blur(20px) saturate(1.06);
  -webkit-backdrop-filter: blur(20px) saturate(1.06);
  border: 1px solid rgba(255, 255, 255, 0.55);
  box-shadow: 0 10px 34px rgba(90, 68, 150, 0.10);
  overflow: hidden;
}
.side-head {
  flex: none;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 14px 16px 10px;
}
.side-head h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 800;
  letter-spacing: 0.4px;
  color: var(--sf-text);
}
.side-count { font-size: 11.5px; color: var(--sf-text-muted); font-weight: 700; }

.side-scroll { flex: 1; min-height: 0; overflow-y: auto; padding: 0 10px 6px; }
.side-scroll::-webkit-scrollbar { width: 5px; }
.side-scroll::-webkit-scrollbar-thumb { background: var(--sf-line-strong); border-radius: 3px; }

.disc-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 10px;
  border-radius: 10px;
  cursor: pointer;
  transition: 0.14s;
}
.disc-row:hover { background: rgba(255, 255, 255, 0.55); }
.disc-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--sf-violet);
  opacity: 0.7;
  flex: none;
}
.disc-name {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  font-weight: 700;
  color: var(--sf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.disc-count { font-size: 11.5px; color: var(--sf-text-muted); font-weight: 700; }

.side-divider { height: 1px; background: rgba(219, 210, 234, 0.8); margin: 8px 6px; }
.side-label {
  padding: 2px 10px 6px;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.6px;
  color: var(--sf-text-muted);
}

.recent-item {
  display: flex;
  align-items: stretch;
  gap: 9px;
  padding: 8px 10px 8px 4px;
  border-radius: 10px;
  cursor: pointer;
  transition: 0.14s;
}
.recent-item:hover { background: rgba(255, 255, 255, 0.5); }
.recent-bar {
  width: 3px;
  border-radius: 2px;
  background: var(--sf-violet);
  opacity: 0.5;
  flex: none;
}
.recent-text { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.recent-name {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--sf-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.recent-meta { font-size: 11px; color: var(--sf-text-muted); font-weight: 600; }
.recent-time { font-size: 10.5px; color: var(--sf-text-muted); font-weight: 600; flex: none; padding-top: 2px; }

.side-empty { padding: 14px 10px; font-size: 12px; color: var(--sf-text-muted); font-weight: 600; }

.side-skeleton { padding: 4px 6px; display: flex; flex-direction: column; gap: 9px; }
.sk-line {
  height: 30px;
  border-radius: 8px;
  background: linear-gradient(90deg, rgba(241, 236, 250, 0.8) 0%, rgba(230, 223, 243, 0.9) 50%, rgba(241, 236, 250, 0.8) 100%);
  background-size: 200% 100%;
  animation: shimmer 1.2s linear infinite;
}
@keyframes shimmer { 0% { background-position: 200% 0; } 100% { background-position: -200% 0; } }

.side-foot {
  flex: none;
  padding: 9px 16px;
  border-top: 1px solid rgba(219, 210, 234, 0.75);
  font-size: 10.5px;
  font-weight: 600;
  color: var(--sf-text-muted);
}

/* ============ 响应式 ============ */
@media (max-width: 1080px) {
  .home-grid { grid-template-columns: minmax(0, 1fr); }
  .side-panel { display: none; }
}
@media (max-width: 720px) {
  .home { padding: 10px; }
  .chat-head { padding: 10px 12px; }
  .chat-title { font-size: 14.5px; }
  .msg-body { max-width: 88%; }
}
</style>
