import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000
})

// 请求拦截器：自动带上 token
api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：处理 401
api.interceptors.response.use(
  response => response,
  error => {
    if (error.response?.status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userId')
      localStorage.removeItem('username')
      window.location.href = '/login'
    }
    return Promise.reject(error)
  }
)

// 给静态资源链接（/uploads/**）附加 token：iframe、下载、fetch 无法带请求头时使用
export const withToken = (url) => {
  if (!url) return url
  const token = localStorage.getItem('token') || ''
  return url + (url.includes('?') ? '&' : '?') + 'token=' + encodeURIComponent(token)
}

// 学科（最顶层：如 考研数学 / 408）
export const getDisciplines = () => api.get('/disciplines')
export const getDiscipline = (id) => api.get(`/disciplines/${id}`)
export const createDiscipline = (data) => api.post('/disciplines', data)
export const updateDiscipline = (id, data) => api.put(`/disciplines/${id}`, data)
export const deleteDiscipline = (id) => api.delete(`/disciplines/${id}`)

// 科目
export const getSubjects = (disciplineId = '') =>
  api.get('/subjects', { params: disciplineId ? { discipline_id: disciplineId } : {} })
export const getSubject = (id) => api.get(`/subjects/${id}`)
export const createSubject = (data) => api.post('/subjects', data)
export const updateSubject = (id, data) => api.put(`/subjects/${id}`, data)
export const deleteSubject = (id) => api.delete(`/subjects/${id}`)

// 章节
export const getChapters = (subjectId) => api.get('/chapters', { params: { subject_id: subjectId } })
export const getChapter = (id) => api.get(`/chapters/${id}`)
export const createChapter = (data) => api.post('/chapters', data)
export const updateChapter = (id, data) => api.put(`/chapters/${id}`, data)
export const deleteChapter = (id) => api.delete(`/chapters/${id}`)

// 小节（章节之下、知识点之上）
export const getSections = (chapterId) => api.get('/sections', { params: { chapter_id: chapterId } })
export const getSection = (id) => api.get(`/sections/${id}`)
export const createSection = (data) => api.post('/sections', data)
export const updateSection = (id, data) => api.put(`/sections/${id}`, data)
export const deleteSection = (id) => api.delete(`/sections/${id}`)

// 知识点（现挂小节下；按章节查时后端返回该章节所有小节的知识点）
export const getKnowledgePoints = (chapterId, sectionId = '') =>
  api.get('/knowledge-points', {
    params: sectionId ? { section_id: sectionId } : { chapter_id: chapterId }
  })
export const getKnowledgePoint = (id) => api.get(`/knowledge-points/${id}`)
export const createKnowledgePoint = (data) => api.post('/knowledge-points', data)
export const updateKnowledgePoint = (id, data) => api.put(`/knowledge-points/${id}`, data)
export const deleteKnowledgePoint = (id) => api.delete(`/knowledge-points/${id}`)

// 题目（母题）
export const getProblems = (knowledgePointId) =>
  api.get('/problems', { params: { knowledge_point_id: knowledgePointId } })
export const getProblem = (id) => api.get(`/problems/${id}`)
export const createProblem = (data) => api.post('/problems', data)
export const updateProblem = (id, data) => api.put(`/problems/${id}`, data)
export const deleteProblem = (id) => api.delete(`/problems/${id}`)
export const searchProblems = (query, topK = 5) => api.post('/problems/search', { query, top_k: topK })
export const importProblems = (knowledgePointId, items) =>
  api.post('/problems/import', { knowledge_point_id: knowledgePointId, items })

// 错因分类
export const getErrorMeta = (topic) => api.get('/errors/meta', { params: { topic } })
export const decideErrorType = (answers, specificBehavior) =>
  api.post('/errors/decide', { answers, specific_behavior: specificBehavior })
export const getErrors = (params = {}) => api.get('/errors', { params })
export const createError = (data) => api.post('/errors', data)
export const updateError = (id, data) => api.put(`/errors/${id}`, data)
export const deleteError = (id) => api.delete(`/errors/${id}`)
export const getErrorStatistics = (practiceMode = true) =>
  api.get('/errors/statistics', { params: { practice_mode: practiceMode } })

// 首页学习 Agent（自然语言 -> 结构化预览，确认后才写入）
export const archiveChat = (message, mode = 'strict', history = []) =>
  api.post('/archive/chat', { message, mode, history }, { timeout: 90000 })
// 学习 Agent 录题提交：预览确认后写全字段；撤销走 deleteProblem
export const commitProblemAgent = (data) => api.post('/problems/agent-commit', data)
export const createAttempt = (data) => api.post('/attempts', data)
export const getAttemptOverview = (params) => api.get('/attempts/overview', { params })
// 作答历史明细：targetType 为 problem / knowledge_point
export const getAttemptHistory = (targetType, targetId) =>
  api.get(`/attempts/${targetType}/${targetId}`)
// 错题本：mastered 传 true/false，不传查全部
export const getWrongBook = (params = {}) => api.get('/wrong-book', { params })
export const deleteWrongBook = (id) => api.delete(`/wrong-book/${id}`)
// 学习进度：按题库架构（学科→章节→知识点）聚合
export const getProgress = () => api.get('/progress')

// 学习条目（任意层级下的文本笔记、图片、PDF、文档，与子层级并列）
export const getStudyItems = (params = {}) => api.get('/study-items', { params })
export const getStudyItem = (id) => api.get(`/study-items/${id}`)
export const createStudyItemText = (data) => api.post('/study-items/text', data)
// 文件上传：后端按内容自动分类为 image / pdf / file
export const createStudyItemFile = (name, ownerType, ownerId, file) => {
  const fd = new FormData()
  fd.append('name', name)
  fd.append('owner_type', ownerType)
  fd.append('owner_id', ownerId)
  fd.append('file', file)
  return api.post('/study-items/file', fd, { timeout: 120000 })
}
export const updateStudyItem = (id, data) => api.put(`/study-items/${id}`, data)
export const deleteStudyItem = (id) => api.delete(`/study-items/${id}`)

// 认证
export const register = (data) => api.post('/auth/register', data)
export const login = (data) => api.post('/auth/login', data)
export const getCurrentUser = (token) => api.get('/auth/me', { params: { token } })

// 文件上传（题目正文内嵌图片）
// 不手动设置 Content-Type：交给浏览器生成 multipart boundary，否则可能上传失败
export const uploadImage = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return api.post('/upload', fd, { timeout: 60000 })
}

export default api
