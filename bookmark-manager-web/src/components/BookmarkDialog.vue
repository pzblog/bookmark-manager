<template>
  <el-dialog
    :model-value="visible"
    :title="form.id ? '编辑网址' : '添加网址'"
    width="520px"
    @close="emit('update:visible', false)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item label="网站名称" prop="websiteName">
        <el-input v-model="form.websiteName" maxlength="128" placeholder="例如：GitHub" />
      </el-form-item>
      <el-form-item label="网站地址" prop="websiteUrl">
        <el-input
          v-model="form.websiteUrl"
          maxlength="1024"
          placeholder="https://example.com"
          @blur="fetchFavicon"
        />
      </el-form-item>
      <div class="category-row">
        <el-form-item label="一级分类" class="half">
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
        <el-form-item label="二级分类" class="half">
          <el-select
            v-model="level2Id"
            clearable
            placeholder="可选"
            style="width: 100%"
            :disabled="!level1Id || level2Options.length === 0"
            @change="syncCategoryId"
          >
            <el-option
              v-for="item in level2Options"
              :key="item.id"
              :label="item.categoryName"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </div>
      <el-form-item label="网站描述">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          maxlength="512"
          placeholder="选填"
        />
      </el-form-item>
      <div class="favicon-preview">
        <img :src="resolveFaviconUrl(form.faviconUrl)" alt="网站图标预览" @error="onFaviconError" />
        <div>
          <strong>图标预览</strong>
          <p>{{ faviconHint }}</p>
        </div>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { previewFaviconApi } from '@/api/website'
import type { Category, Website, WebsiteForm } from '@/types'
import { DEFAULT_FAVICON, onFaviconError, resolveFaviconUrl } from '@/utils/favicon'

const props = defineProps<{
  visible: boolean
  categories: Category[]
  editing?: Website | null
  /** 新增时默认带入的一级分类 ID */
  defaultCategoryId?: number | null
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'submit', form: WebsiteForm): void
}>()

const formRef = ref<FormInstance>()
const saving = ref(false)
const faviconLoading = ref(false)
const level1Id = ref<number | null>(null)
const level2Id = ref<number | null>(null)

const form = reactive<WebsiteForm>({
  websiteName: '',
  websiteUrl: '',
  categoryId: null,
  description: '',
  faviconUrl: DEFAULT_FAVICON,
})

const rules: FormRules = {
  websiteName: [{ required: true, message: '请输入网站名称', trigger: 'blur' }],
  websiteUrl: [
    { required: true, message: '请输入网站地址', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (!value) {
          callback()
          return
        }
        try {
          const url = new URL(value)
          if (!['http:', 'https:'].includes(url.protocol)) {
            callback(new Error('仅支持 HTTP/HTTPS'))
            return
          }
          callback()
        } catch {
          callback(new Error('网址格式不正确'))
        }
      },
      trigger: 'blur',
    },
  ],
}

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

const faviconHint = computed(() => {
  if (faviconLoading.value) return '正在获取网站图标...'
  if (!form.faviconUrl || form.faviconUrl === DEFAULT_FAVICON) return '将使用默认图标'
  return '已自动识别网站图标'
})

watch(
  () => props.visible,
  (visible) => {
    if (!visible) return
    if (props.editing) {
      form.id = props.editing.id
      form.websiteName = props.editing.websiteName
      form.websiteUrl = props.editing.websiteUrl
      form.description = props.editing.description || ''
      form.faviconUrl = props.editing.faviconUrl || DEFAULT_FAVICON
      hydrateCategory(props.editing.categoryId ?? null)
    } else {
      form.id = undefined
      form.websiteName = ''
      form.websiteUrl = ''
      form.description = ''
      form.faviconUrl = DEFAULT_FAVICON
      hydrateCategory(props.defaultCategoryId ?? null)
    }
  },
)

function hydrateCategory(categoryId: number | null) {
  if (!categoryId) {
    level1Id.value = null
    level2Id.value = null
    form.categoryId = null
    return
  }
  const category = props.categories.find((item) => item.id === categoryId)
  if (!category) {
    level1Id.value = null
    level2Id.value = null
    form.categoryId = categoryId
    return
  }
  if (category.parentId && category.parentId > 0) {
    level1Id.value = category.parentId
    level2Id.value = category.id
  } else {
    level1Id.value = category.id
    level2Id.value = null
  }
  syncCategoryId()
}

function onLevel1Change() {
  level2Id.value = null
  syncCategoryId()
}

function syncCategoryId() {
  form.categoryId = level2Id.value || level1Id.value || null
}

async function fetchFavicon() {
  if (!form.websiteUrl) return
  try {
    void new URL(form.websiteUrl)
  } catch {
    return
  }
  faviconLoading.value = true
  try {
    const preview = await previewFaviconApi(form.websiteUrl)
    form.faviconUrl = preview.faviconUrl || DEFAULT_FAVICON
  } catch {
    form.faviconUrl = DEFAULT_FAVICON
  } finally {
    faviconLoading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  syncCategoryId()
  saving.value = true
  try {
    emit('submit', { ...form })
  } finally {
    saving.value = false
  }
}
</script>

<style scoped lang="scss">
.category-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.half {
  margin-bottom: 18px;
}

.favicon-preview {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 12px;
  border-radius: var(--bm-radius);
  background: var(--bm-surface-soft);
  border: 1px solid var(--bm-border);
}

.favicon-preview img {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  object-fit: contain;
  background: #fff;
}

.favicon-preview p {
  margin: 4px 0 0;
  color: var(--bm-muted);
  font-size: 0.82rem;
}

@media (max-width: 560px) {
  .category-row {
    grid-template-columns: 1fr;
  }
}
</style>
