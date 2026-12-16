<template>
  <div class="analysis-page">
    <el-tabs v-model="activeTab" class="analysis-tabs">
      <el-tab-pane label="错因分析" name="error">
        <ErrorAnalysis />
      </el-tab-pane>
      <el-tab-pane label="错题本" name="wrong">
        <WrongBook />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import ErrorAnalysis from './ErrorAnalysis.vue'
import WrongBook from './WrongBook.vue'

const activeTab = ref('error')
</script>

<style scoped>
.analysis-page {
  height: 100%;
  overflow: auto;
  padding: 16px;
  box-sizing: border-box;
  background: transparent;
}

.analysis-tabs :deep(.el-tabs__header) {
  margin-bottom: 12px;
}

.analysis-tabs :deep(.el-tabs__item) {
  color: var(--sf-text-dim);
}

.analysis-tabs :deep(.el-tabs__item.is-active) {
  color: var(--sf-mint);
}

.analysis-tabs :deep(.el-card) {
  background: var(--sf-glass);
  backdrop-filter: var(--sf-glass-blur);
  -webkit-backdrop-filter: var(--sf-glass-blur);
  border-color: rgba(255, 255, 255, 0.55);
  color: var(--sf-text);
}
</style>
