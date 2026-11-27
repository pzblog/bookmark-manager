<template>
  <el-dialog
    :model-value="visible"
    title="导入 Chrome 书签"
    width="680px"
    :close-on-click-modal="!importing"
    @close="onClose"
  >
    <div v-if="step === 'select'" class="panel">
      <p class="desc">请选择从 Chrome 浏览器导出的 HTML 书签文件，支持格式：HTML、HTM。</p>
      <el-upload
        drag
        :auto-upload="false"
        :show-file-list="false"
        accept=".html,.htm,text/html"
        :on-change="onFileChange"
      >
        <div class="upload-inner">
          <el-icon :size="36"><UploadFilled /></el-icon>
          <p>将文件拖到此处，或 <em>点击选择文件</em></p>
          <small>单文件最大 10MB，无需手动整理内容</small>
        </div>
      </el-upload>

      <div v-if="selectedFile" class="file-card">
        <div>
          <strong>{{ selectedFile.name }}</strong>
          <p>{{ formatSize(selectedFile.size) }}</p>
        </div>
        <el-button link type="danger" @click="clearFile">移除</el-button>
      </div>
    </div>

    <div v-else-if="step === 'preview'" class="panel">
      <div class="stats">
        <div class="stat"><strong>{{ preview?.totalCount || 0 }}</strong><span>发现网址</span></div>
        <div class="stat"><strong>{{ preview?.folderCount || 0 }}</strong><span>文件夹</span></div>
        <div class="stat"><strong>{{ preview?.importableCount || 0 }}</strong><span>可导入</span></div>
        <div class="stat"><strong>{{ preview?.duplicateCount || 0 }}</strong><span>重复</span></div>
        <div class="stat"><strong>{{ preview?.invalidCount || 0 }}</strong><span>无效</span></div>
      </div>
      <p class="hint">将按文件夹自动创建分类；重复网址会跳过。导入时逐条写入，并按域名解析网站图标（绝对地址）。</p>
      <el-table v-if="preview?.items?.length" :data="preview.items" height="240" size="small">
        <el-table-column prop="websiteName" label="名称" min-width="120" />
        <el-table-column prop="websiteUrl" label="网址" min-width="180" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="分类" width="120">
          <template #default="{ row }">{{ row.categoryName || '未分类' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.duplicate ? 'warning' : 'success'" size="small">
              {{ row.duplicate ? '重复' : '新增' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="(preview?.totalCount || 0) > (preview?.items?.length || 0)" class="hint">
        仅展示部分预览条目，导入时会处理全部可导入网址。
      </p>
    </div>

    <div v-else-if="step === 'importing'" class="panel">
      <div class="progress-head">
        <div>
          <strong>正在导入</strong>
          <p>{{ progressText }}</p>
        </div>
        <span class="progress-percent">{{ progressPercent }}%</span>
      </div>
      <el-progress :percentage="progressPercent" :stroke-width="10" striped :striped-flow="importing" />
      <div class="stats stats-4">
        <div class="stat"><strong>{{ live.success }}</strong><span>已导入</span></div>
        <div class="stat"><strong>{{ live.duplicate }}</strong><span>跳过重复</span></div>
        <div class="stat"><strong>{{ live.failed }}</strong><span>失败</span></div>
        <div class="stat"><strong>{{ live.processed }} / {{ live.total }}</strong><span>进度</span></div>
      </div>
      <el-table :data="liveRows" height="260" size="small">
        <el-table-column prop="websiteName" label="名称" min-width="120" show-overflow-tooltip />
        <el-table-column prop="websiteUrl" label="网址" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-else-if="step === 'result'" class="panel result">
      <h3>导入完成</h3>
      <div class="stats stats-4">
        <div class="stat"><strong>{{ result?.successCount || 0 }}</strong><span>成功导入</span></div>
        <div class="stat"><strong>{{ result?.duplicateCount || 0 }}</strong><span>跳过重复</span></div>
        <div class="stat"><strong>{{ result?.invalidCount || 0 }}</strong><span>跳过无效</span></div>
        <div class="stat"><strong>{{ result?.failedCount || 0 }}</strong><span>失败</span></div>
      </div>
    </div>

    <template #footer>
      <template v-if="step === 'select'">
        <el-button @click="onClose">取消</el-button>
        <el-button type="primary" :disabled="!selectedFile" :loading="parsing" @click="parseFile">
          解析文件
        </el-button>
      </template>
      <template v-else-if="step === 'preview'">
        <el-button :disabled="importing" @click="backToSelect">重新选择</el-button>
        <el-button
          type="primary"
          :disabled="!preview || preview.importableCount <= 0"
          :loading="importing"
          @click="startImport"
        >
          开始导入
        </el-button>
      </template>
      <template v-else-if="step === 'importing'">
        <el-button disabled>导入进行中…</el-button>
      </template>
      <template v-else>
        <el-button type="primary" @click="finish">完成</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { UploadFile } from 'element-plus'
import { confirmImportApi, previewImportApi } from '@/api/website'
import type { ImportBatchItem, ImportPreview, ImportResult } from '@/types'

const BATCH_SIZE = 1

const props = defineProps<{ visible: boolean }>()
const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'done'): void
}>()

const step = ref<'select' | 'preview' | 'importing' | 'result'>('select')
const selectedFile = ref<File | null>(null)
const parsing = ref(false)
const importing = ref(false)
const preview = ref<ImportPreview | null>(null)
const result = ref<ImportResult | null>(null)
const liveRows = ref<ImportBatchItem[]>([])
const live = reactive({
  success: 0,
  failed: 0,
  duplicate: 0,
  processed: 0,
  total: 0,
  invalid: 0,
})

const progressPercent = computed(() => {
  if (!live.total) return 0
  return Math.min(100, Math.round((live.processed / live.total) * 100))
})

const progressText = computed(() => {
  if (!live.total) return '准备中…'
  return `已处理 ${live.processed} / ${live.total} 条`
})

watch(
  () => props.visible,
  (visible) => {
    if (visible) {
      reset()
    }
  },
)

function reset() {
  step.value = 'select'
  selectedFile.value = null
  parsing.value = false
  importing.value = false
  preview.value = null
  result.value = null
  liveRows.value = []
  live.success = 0
  live.failed = 0
  live.duplicate = 0
  live.processed = 0
  live.total = 0
  live.invalid = 0
}

function onClose() {
  if (importing.value) return
  emit('update:visible', false)
}

function onFileChange(uploadFile: UploadFile) {
  const raw = uploadFile.raw
  if (!raw) return
  const name = raw.name.toLowerCase()
  if (!name.endsWith('.html') && !name.endsWith('.htm')) {
    ElMessage.error('仅支持 HTML / HTM 文件')
    return
  }
  if (raw.size > 10 * 1024 * 1024) {
    ElMessage.error('文件大小不能超过 10MB')
    return
  }
  selectedFile.value = raw
}

function clearFile() {
  selectedFile.value = null
}

function backToSelect() {
  step.value = 'select'
  preview.value = null
}

async function parseFile() {
  if (!selectedFile.value) return
  parsing.value = true
  try {
    preview.value = await previewImportApi(selectedFile.value)
    step.value = 'preview'
  } finally {
    parsing.value = false
  }
}

async function startImport() {
  if (!preview.value?.importToken) return
  importing.value = true
  step.value = 'importing'
  liveRows.value = []
  live.success = 0
  live.failed = 0
  live.duplicate = preview.value.duplicateCount || 0
  live.invalid = preview.value.invalidCount || 0
  live.processed = 0
  live.total = preview.value.importableCount || 0

  let last: ImportResult | null = null
  try {
    let finished = false
    while (!finished) {
      last = await confirmImportApi(preview.value.importToken, BATCH_SIZE)
      live.success = last.successCount || 0
      live.failed = last.failedCount || 0
      live.duplicate = last.duplicateCount || 0
      live.invalid = last.invalidCount || 0
      live.processed = last.processedCount || live.processed
      live.total = last.totalCount ?? live.total
      if (last.items?.length) {
        liveRows.value = [...last.items, ...liveRows.value].slice(0, 80)
      }
      finished = last.finished === true || live.processed >= live.total
    }
    result.value = last
    step.value = 'result'
    ElMessage.success('导入完成')
  } catch {
    if (last) {
      result.value = last
      step.value = 'result'
      ElMessage.warning('导入中断，已保存当前进度')
    } else {
      step.value = 'preview'
    }
  } finally {
    importing.value = false
  }
}

function finish() {
  emit('done')
  emit('update:visible', false)
}

function statusType(status: string) {
  if (status === 'success') return 'success'
  if (status === 'duplicate') return 'warning'
  return 'danger'
}

function statusLabel(status: string) {
  if (status === 'success') return '已导入'
  if (status === 'duplicate') return '重复'
  if (status === 'failed') return '失败'
  return status
}

function formatSize(size: number) {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}
</script>

<style scoped lang="scss">
.panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.desc,
.hint {
  margin: 0;
  color: var(--bm-muted);
  font-size: 0.9rem;
  line-height: 1.5;
}

.upload-inner {
  padding: 18px 8px;
  color: var(--bm-text-secondary);
}

.upload-inner em {
  color: var(--bm-primary);
  font-style: normal;
}

.upload-inner small {
  display: block;
  margin-top: 6px;
  color: var(--bm-muted);
}

.file-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: var(--bm-radius);
  border: 1px solid var(--bm-border);
  background: var(--bm-surface-soft);
}

.file-card p {
  margin: 4px 0 0;
  color: var(--bm-muted);
  font-size: 0.8rem;
}

.stats {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.stats-4 {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 10px;
  border-radius: 10px;
  background: var(--bm-surface-soft);
  border: 1px solid var(--bm-border);
  text-align: center;
}

.stat strong {
  font-size: 1.05rem;
}

.stat span {
  color: var(--bm-muted);
  font-size: 0.72rem;
}

.progress-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.progress-head p {
  margin: 4px 0 0;
  color: var(--bm-muted);
  font-size: 0.82rem;
}

.progress-percent {
  font-size: 1.1rem;
  font-weight: 700;
  color: var(--bm-primary);
}

.result h3 {
  margin: 0;
  text-align: center;
}

@media (max-width: 720px) {
  .stats,
  .stats-4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
