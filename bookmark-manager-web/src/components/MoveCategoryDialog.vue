<template>
  <el-dialog
    :model-value="visible"
    title="移动分类"
    width="420px"
    append-to-body
    destroy-on-close
    @close="emit('update:visible', false)"
  >
    <p v-if="website" class="hint">
      将「{{ website.websiteName }}」移动到：
    </p>

    <el-form label-position="top">
      <el-form-item label="一级分类">
        <el-select
          v-model="level1Id"
          clearable
          placeholder="未分类"
          style="width: 100%"
          @change="onLevel1Change"
        >
          <el-option
            v-for="item in level1Options"
            :key="item.id"
            :label="item.categoryName"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="二级分类">
        <el-select
          v-model="level2Id"
          clearable
          placeholder="可选，不选则放在一级分类下"
          style="width: 100%"
          :disabled="!level1Id || level2Options.length === 0"
        >
          <el-option
            v-for="item in level2Options"
            :key="item.id"
            :label="item.categoryName"
            :value="item.id"
          />
        </el-select>
        <p v-if="level1Id && level2Options.length === 0" class="tip">该一级分类下暂无二级分类</p>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">确定移动</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { Category, Website } from '@/types'

const props = defineProps<{
  visible: boolean
  website: Website | null
  categories: Category[]
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'confirm', website: Website, categoryId: number | null): void
}>()

const level1Id = ref<number | null>(null)
const level2Id = ref<number | null>(null)
const saving = ref(false)

const level1Options = computed(() =>
  props.categories
    .filter((item) => !item.parentId || item.parentId === 0)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id),
)

const level2Options = computed(() => {
  if (!level1Id.value) return []
  return props.categories
    .filter((item) => item.parentId === level1Id.value)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
})

watch(
  () => [props.visible, props.website] as const,
  ([visible, website]) => {
    if (!visible || !website) return
    hydrate(website.categoryId ?? null)
  },
)

function hydrate(categoryId: number | null) {
  if (!categoryId) {
    level1Id.value = null
    level2Id.value = null
    return
  }
  const category = props.categories.find((item) => item.id === categoryId)
  if (!category) {
    level1Id.value = null
    level2Id.value = null
    return
  }
  if (category.parentId && category.parentId > 0) {
    level1Id.value = category.parentId
    level2Id.value = category.id
  } else {
    level1Id.value = category.id
    level2Id.value = null
  }
}

function onLevel1Change() {
  level2Id.value = null
}

async function submit() {
  if (!props.website || saving.value) return
  saving.value = true
  try {
    const categoryId = level2Id.value || level1Id.value || null
    emit('confirm', props.website, categoryId)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped lang="scss">
.hint {
  margin: 0 0 14px;
  color: var(--bm-text-secondary);
  font-size: 0.9rem;
  word-break: break-word;
}

.tip {
  margin: 6px 0 0;
  color: var(--bm-muted);
  font-size: 0.78rem;
}
</style>
