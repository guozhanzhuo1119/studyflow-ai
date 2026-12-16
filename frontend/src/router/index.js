import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import Home from '../views/Home.vue'
import SubjectList from '../views/SubjectList.vue'
import ChapterList from '../views/ChapterList.vue'
import KnowledgePointList from '../views/KnowledgePointList.vue'
import ProblemList from '../views/ProblemList.vue'
import Analysis from '../views/Analysis.vue'
import Progress from '../views/Progress.vue'
import Quiz from '../views/Quiz.vue'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: Login
  },
  {
    path: '/',
    name: 'Home',
    component: Home,
    meta: { requiresAuth: true }
  },
  {
    path: '/subjects',
    name: 'Subjects',
    component: SubjectList,
    meta: { requiresAuth: true }
  },
  {
    path: '/subjects/:subjectId',
    name: 'Chapters',
    component: ChapterList,
    meta: { requiresAuth: true }
  },
  {
    path: '/chapters/:chapterId',
    name: 'KnowledgePoints',
    component: KnowledgePointList,
    meta: { requiresAuth: true }
  },
  {
    path: '/knowledge-points/:kpId',
    name: 'Problems',
    component: ProblemList,
    meta: { requiresAuth: true }
  },
  {
    path: '/quiz',
    name: 'Quiz',
    component: Quiz,
    meta: { requiresAuth: true }
  },
  {
    path: '/errors',
    name: 'Analysis',
    component: Analysis,
    meta: { requiresAuth: true }
  },
  {
    path: '/wrong-book',
    redirect: '/errors',
    meta: { requiresAuth: true }
  },
  {
    path: '/progress',
    name: 'Progress',
    component: Progress,
    meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  if (to.meta.requiresAuth && !token) {
    next('/login')
  } else {
    next()
  }
})

export default router
