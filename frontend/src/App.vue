<template>
  <el-container style="height: 100vh">
    <el-header v-if="!isQuiz" class="sf-header">
      <div class="sf-brand">
        <span class="sf-brand-dot"></span>
        <span class="sf-brand-name">学流智学</span>
        <span class="sf-brand-sub">AI 学习工作台</span>
      </div>
      <el-menu mode="horizontal" :ellipsis="false" class="sf-menu" router>
        <el-menu-item index="/">首页</el-menu-item>
        <el-menu-item index="/subjects">题库</el-menu-item>
        <el-menu-item index="/errors">错因分析</el-menu-item>
        <el-menu-item index="/progress">学习进度</el-menu-item>
      </el-menu>
      <div class="sf-header-right">
        <el-button class="sf-bg-btn" size="small" @click="bgDialogVisible = true">背景</el-button>
        <span v-if="username" class="sf-welcome">欢迎，{{ username }}</span>
        <span class="sf-avatar">{{ (username || '学')[0] }}</span>
        <el-button v-if="username" class="sf-logout" size="small" @click="logout">退出</el-button>
      </div>
    </el-header>

    <!-- 背景设置：每个分组单独换图 -->
    <el-dialog v-model="bgDialogVisible" title="背景设置" width="580px" append-to-body class="bg-dialog">
      <p class="bg-tip">每个分组可以单独设置背景图，未设置的沿用默认图。图片只保存在当前设备。</p>
      <div v-for="g in BG_GROUPS" :key="g.key" class="bg-row">
        <div class="bg-thumb" :style="{ backgroundImage: `url('${bgState[g.key] || defaultBg}')` }"></div>
        <div class="bg-meta">
          <div class="bg-name">{{ g.name }}</div>
          <div class="bg-desc">{{ g.desc }}</div>
        </div>
        <div class="bg-actions">
          <el-button size="small" type="primary" @click="pickBg(g.key)">上传</el-button>
          <el-button size="small" text :disabled="!bgState[g.key]" @click="resetBg(g.key)">恢复默认</el-button>
        </div>
      </div>
      <input ref="bgFileInput" type="file" accept="image/*" hidden @change="onBgFile" />
    </el-dialog>
    <el-main class="sf-main" :class="{ 'sf-main-quiz': isQuiz }">
      <router-view />
    </el-main>
    <div v-if="!isQuiz" class="sf-status">
      <span class="sf-status-left"><i class="sf-dot"></i>学习服务已连接</span>
      <span class="sf-status-right">本地进度已同步</span>
    </div>
  </el-container>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import defaultBg from './assets/hero-banner.jpg'

const route = useRoute()
const router = useRouter()
const username = ref(localStorage.getItem('username') || '')
// 做题页是全屏专注模式，隐藏顶栏、状态栏和悬浮球
const isQuiz = computed(() => route.path === '/quiz')

/* ---------- 分页面背景 ---------- */
const BG_GROUPS = [
  { key: 'home', name: '首页', desc: '对话归档 · 知识结构' },
  { key: 'chat', name: '聊天框背景', desc: '首页对话卡片（独立于首页背景）' },
  { key: 'study', name: '题库 · 知识点 · 章节', desc: '题库、章节、知识点、题目' },
  { key: 'stats', name: '学习进度 · 错因分析', desc: '进度统计与错因报表' },
  { key: 'auth', name: '登录 · 做题', desc: '登录页与专注做题页' }
]
const BG_PREFIX = 'sf_bg_'
const LEGACY_KEY = 'sf_hero_image'
const bgDialogVisible = ref(false)
const bgState = reactive({ home: '', chat: '', study: '', stats: '', auth: '' })
const bgFileInput = ref(null)
const pendingGroup = ref('')

// 路由 → 背景分组
const routeGroup = (path) => {
  if (path === '/') return 'home'
  if (path === '/login' || path === '/quiz') return 'auth'
  if (path === '/progress' || path === '/errors' || path === '/wrong-book') return 'stats'
  return 'study'
}

const readBg = (key) => {
  const own = localStorage.getItem(BG_PREFIX + key)
  if (own && own.startsWith('data:image/')) return own
  // 聊天框背景完全独立，不继承旧版全站单图
  if (key === 'chat') return ''
  // 兼容旧版全站单图
  const legacy = localStorage.getItem(LEGACY_KEY)
  if (legacy && legacy.startsWith('data:image/')) return legacy
  return ''
}

// 读取四个分组的当前背景到响应式状态（同时刷新面板缩略图）
const loadBgState = () => {
  BG_GROUPS.forEach(g => { bgState[g.key] = readBg(g.key) })
}

// 把当前路由分组的背景 + 独立的聊天框背景写入 CSS 变量
const applyPageBg = () => {
  const img = bgState[routeGroup(route.path)] || defaultBg
  document.documentElement.style.setProperty('--sf-page-bg', `url("${img}")`)
  // 聊天框背景独立于页面分组，单独写入变量供首页对话卡片使用
  const chatImg = bgState.chat || defaultBg
  document.documentElement.style.setProperty('--sf-chat-bg', `url("${chatImg}")`)
}

const pickBg = (key) => {
  pendingGroup.value = key
  bgFileInput.value?.click()
}

const onBgFile = (e) => {
  const file = e.target.files?.[0]
  const key = pendingGroup.value
  if (!file || !key) return
  if (!file.type.startsWith('image/')) {
    ElMessage.error('请选择图片文件')
    e.target.value = ''
    return
  }
  if (file.size > 4 * 1024 * 1024) {
    ElMessage.error('图片请不要超过 4MB')
    e.target.value = ''
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    try {
      localStorage.setItem(BG_PREFIX + key, reader.result)
      loadBgState()
      applyPageBg()
      window.dispatchEvent(new Event('sf-bg-changed'))
      ElMessage.success('背景已更新')
    } catch (err) {
      ElMessage.error('保存失败，图片可能过大')
    }
  }
  reader.onerror = () => ElMessage.error('读取图片失败')
  reader.readAsDataURL(file)
  e.target.value = ''
}

const resetBg = (key) => {
  localStorage.removeItem(BG_PREFIX + key)
  loadBgState()
  applyPageBg()
  window.dispatchEvent(new Event('sf-bg-changed'))
  ElMessage.success('已恢复默认')
}

watch(() => route.path, () => applyPageBg())

onMounted(() => {
  loadBgState()
  applyPageBg()
  // 监听 storage 变化
  window.addEventListener('storage', () => {
    username.value = localStorage.getItem('username') || ''
    loadBgState()
    applyPageBg()
  })
  // 首页换背景后同步
  window.addEventListener('sf-bg-changed', () => {
    loadBgState()
    applyPageBg()
  })
  // 页面内按钮唤起背景设置
  window.addEventListener('sf-open-bg-dialog', () => { bgDialogVisible.value = true })
})

const logout = () => {
  localStorage.removeItem('token')
  localStorage.removeItem('userId')
  localStorage.removeItem('username')
  username.value = ''
  router.push('/login')
}
</script>

<style scoped>
.sf-header {
  display: flex;
  align-items: center;
  gap: 20px;
  height: 60px;
  background: rgba(250, 248, 253, 0.76);
  backdrop-filter: blur(18px) saturate(1.05);
  -webkit-backdrop-filter: blur(18px) saturate(1.05);
  border-bottom: 1px solid var(--sf-line);
  box-shadow: 0 2px 14px rgba(90, 68, 150, 0.07);
  position: relative;
}
.sf-brand { display: flex; align-items: center; gap: 10px; flex: none; }
.sf-brand-dot {
  width: 16px;
  height: 16px;
  border-radius: 6px;
  background: linear-gradient(135deg, #7C5CC4, #B06AC4);
  box-shadow: 0 3px 10px rgba(124, 92, 196, 0.35);
}
.sf-brand-name {
  font-size: 19px;
  font-weight: 900;
  color: var(--sf-violet-deep);
  letter-spacing: 0.5px;
}
.sf-brand-sub {
  font-size: 11px;
  color: var(--sf-text-muted);
  padding-left: 10px;
  border-left: 1px solid var(--sf-line);
  font-weight: 600;
  letter-spacing: 0.3px;
}
.sf-menu { background: transparent; border-bottom: none; flex: none; }
.sf-menu .el-menu-item {
  color: var(--sf-text-dim);
  border-bottom: 2px solid transparent;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.3px;
  transition: color 0.16s, background 0.16s;
}
.sf-menu .el-menu-item:hover { background: var(--sf-violet-soft); color: var(--sf-violet-deep); }
.sf-menu .el-menu-item.is-active {
  color: var(--sf-violet-deep);
  border-bottom: 2px solid var(--sf-violet);
  background: var(--sf-violet-soft);
}
.sf-header-right { margin-left: auto; display: flex; align-items: center; gap: 12px; }
.sf-welcome { color: var(--sf-text-muted); font-size: 13px; font-weight: 600; }
.sf-bg-btn {
  background: var(--sf-violet-soft);
  border: 1px solid var(--sf-violet-line);
  color: var(--sf-violet-deep);
  border-radius: 9px;
  font-weight: 700;
}
.sf-bg-btn:hover {
  background: rgba(124, 92, 196, 0.16);
  border-color: var(--sf-violet);
  color: var(--sf-violet-deep);
}
.sf-avatar {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: linear-gradient(135deg, #7C5CC4, #B06AC4);
  color: #fff;
  font-weight: 900;
  font-size: 14px;
  box-shadow: 0 4px 12px rgba(124, 92, 196, 0.3);
}
.sf-logout {
  background: transparent;
  border: 1px solid var(--sf-line);
  border-radius: 9px;
  color: var(--sf-text-muted);
  font-weight: 600;
}
.sf-logout:hover {
  border-color: var(--sf-red);
  color: var(--sf-red);
  background: rgba(232, 96, 122, 0.08);
}
.sf-main { padding: 0; overflow: hidden; }
.sf-main-quiz { padding: 0; }
.sf-status {
  flex: none;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  background: rgba(250, 248, 253, 0.62);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  border-top: 1px solid var(--sf-line);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.3px;
  color: var(--sf-text-muted);
}
.sf-status-left { display: flex; align-items: center; gap: 8px; }
.sf-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--sf-lime);
  box-shadow: 0 0 0 3px rgba(95, 184, 154, 0.18);
  animation: sf-blink 1.8s ease-in-out infinite;
}
@keyframes sf-blink { 0%, 100% { opacity: 1; } 50% { opacity: 0.4; } }

/* ---------- 背景设置面板 ---------- */
.bg-dialog :deep(.el-dialog__body) { padding-top: 6px; }
.bg-tip {
  margin: 0 0 14px;
  font-size: 12px;
  color: var(--sf-text-muted);
  line-height: 1.6;
}
.bg-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  border-top: 1px solid var(--sf-line);
}
.bg-row:first-of-type { border-top: none; }
.bg-thumb {
  width: 104px;
  height: 62px;
  flex: none;
  border-radius: 10px;
  border: 1px solid var(--sf-line);
  background-size: cover;
  background-position: center;
  box-shadow: 0 2px 8px rgba(90, 68, 150, 0.10);
}
.bg-meta { min-width: 0; flex: 1; }
.bg-name {
  font-size: 14px;
  font-weight: 800;
  color: var(--sf-text);
  margin-bottom: 3px;
}
.bg-desc {
  font-size: 12px;
  color: var(--sf-text-muted);
  line-height: 1.5;
}
.bg-actions { display: flex; align-items: center; gap: 6px; flex: none; }
</style>
