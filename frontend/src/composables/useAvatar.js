import { ref, computed } from 'vue'
import defaultAvatar from '../assets/xinyuehu.png'

/**
 * 心月狐头像（全站共享）
 * - 存在 localStorage 的 sf_avatar，内容是 base64 dataURL
 * - 模块级 ref，Home.vue 换图后 App.vue 的悬浮球会同步更新
 */
const STORAGE_KEY = 'sf_avatar'
const MAX_SIZE = 2 * 1024 * 1024 // 2MB，避免撑爆 localStorage 配额

const customAvatar = ref('')

const readStored = () => {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    customAvatar.value = saved && saved.startsWith('data:image/') ? saved : ''
  } catch (e) {
    customAvatar.value = ''
  }
}

readStored()

const avatarSrc = computed(() => customAvatar.value || defaultAvatar)
const hasCustomAvatar = computed(() => !!customAvatar.value)

const setAvatar = (file) => {
  return new Promise((resolve, reject) => {
    if (!file) return reject(new Error('没有选择文件'))
    if (!file.type.startsWith('image/')) return reject(new Error('请选择图片文件'))
    if (file.size > MAX_SIZE) return reject(new Error('图片不能超过 2MB'))

    const reader = new FileReader()
    reader.onload = () => {
      try {
        localStorage.setItem(STORAGE_KEY, reader.result)
        customAvatar.value = reader.result
        resolve(reader.result)
      } catch (e) {
        reject(new Error('图片太大，本地存储空间不足'))
      }
    }
    reader.onerror = () => reject(new Error('读取图片失败'))
    reader.readAsDataURL(file)
  })
}

const resetAvatar = () => {
  try {
    localStorage.removeItem(STORAGE_KEY)
  } catch (e) { /* 忽略 */ }
  customAvatar.value = ''
}

export function useAvatar() {
  return { avatarSrc, hasCustomAvatar, setAvatar, resetAvatar }
}
