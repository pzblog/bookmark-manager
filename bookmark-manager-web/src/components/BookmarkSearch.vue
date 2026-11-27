<template>
  <div class="search-box">
    <el-input
      v-model="inner"
      clearable
      placeholder="搜索网站名称、域名或网址..."
      :prefix-icon="Search"
      @keyup.enter="emit('search')"
      @clear="emit('search')"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'

const props = defineProps<{ modelValue: string }>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'search'): void
}>()

const inner = ref(props.modelValue)
let timer: number | undefined

watch(
  () => props.modelValue,
  (value) => {
    inner.value = value
  },
)

watch(inner, (value) => {
  emit('update:modelValue', value)
  window.clearTimeout(timer)
  timer = window.setTimeout(() => emit('search'), 280)
})
</script>

<style scoped lang="scss">
.search-box {
  flex: 1;
  min-width: 180px;
  max-width: 680px;
}

:deep(.el-input__wrapper) {
  border-radius: 10px;
  min-height: 44px;
  background: var(--bm-surface);
  box-shadow: inset 0 0 0 1px var(--bm-border);
}

@media (max-width: 900px) {
  .search-box {
    max-width: none;
    width: 100%;
  }
}
</style>
