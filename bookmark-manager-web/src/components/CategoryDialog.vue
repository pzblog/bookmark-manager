<template>
  <el-dialog
    :model-value="visible"
    title="分类管理"
    width="680px"
    class="category-manager"
    destroy-on-close
    @close="emit('update:visible', false)"
  >
    <div class="toolbar">
      <el-input
        v-model="keyword"
        clearable
        maxlength="64"
        placeholder="搜索分类名称..."
        :prefix-icon="Search"
      />
      <el-button type="primary" @click="openCreateLevel1">
        <el-icon><Plus /></el-icon>
        新增一级分类
      </el-button>
    </div>

    <div class="tree-scroll">
      <div v-if="filteredTree.length === 0 && !keyword.trim()" class="empty">
        <el-empty description="暂无分类，点击上方按钮新增一级分类" :image-size="80" />
      </div>
      <div v-else-if="filteredTree.length === 0" class="empty">
        <el-empty description="没有匹配的分类" :image-size="80" />
      </div>

      <template v-else>
        <div
          v-for="node in filteredTree"
          :key="node.id"
          class="tree-block"
        >
          <div
            class="tree-row tree-row--l1"
            :class="{ 'is-dragging': dragState?.id === node.id }"
            draggable="true"
            @dragstart="onDragStart('l1', node.id)"
            @dragend="onDragEnd"
            @dragover.prevent="onDragOver($event, 'l1', node.id)"
            @drop="onDropLevel1(node.id)"
          >
            <button
              class="expand"
              type="button"
              :aria-expanded="isExpanded(node.id)"
              @click.stop="toggleExpand(node.id)"
            >
              <el-icon :size="14">
                <ArrowRight v-if="!isExpanded(node.id)" />
                <ArrowDown v-else />
              </el-icon>
            </button>
            <span class="handle" title="拖动排序">⋮⋮</span>
            <el-icon class="folder" :size="18"><Folder /></el-icon>
            <span class="name" :title="node.categoryName">{{ node.categoryName }}</span>
            <span class="count">({{ countLevel1(node.id) }})</span>
            <div class="ops" @click.stop>
              <button
                class="icon-btn"
                type="button"
                :title="store.isFavoriteLevel1(node.id) ? '取消首页常用' : '设为首页常用'"
                @click="store.toggleFavoriteLevel1(node.id)"
              >
                <el-icon>
                  <StarFilled v-if="store.isFavoriteLevel1(node.id)" />
                  <Star v-else />
                </el-icon>
              </button>
              <button class="icon-btn" type="button" title="新增二级分类" @click="openCreateLevel2(node.id)">
                <el-icon><Plus /></el-icon>
              </button>
              <button class="icon-btn" type="button" title="编辑" @click="openEdit(node)">
                <el-icon><Edit /></el-icon>
              </button>
              <button class="icon-btn icon-btn--danger" type="button" title="删除" @click="removeCategory(node)">
                <el-icon><Delete /></el-icon>
              </button>
            </div>
          </div>

          <div v-show="isExpanded(node.id)" class="children">
            <div
              v-for="child in node.children"
              :key="child.id"
              class="tree-row tree-row--l2"
              :class="{ 'is-dragging': dragState?.id === child.id }"
              draggable="true"
              @dragstart="onDragStart('l2', child.id, node.id)"
              @dragend="onDragEnd"
              @dragover.prevent="onDragOver($event, 'l2', child.id, node.id)"
              @drop="onDropLevel2(node.id, child.id)"
            >
              <span class="indent" />
              <span class="handle" title="拖动排序">⋮⋮</span>
              <el-icon class="folder" :size="16"><FolderOpened /></el-icon>
              <span class="name" :title="child.categoryName">{{ child.categoryName }}</span>
              <span class="count">({{ countCategory(child.id) }})</span>
              <div class="ops" @click.stop>
                <button class="icon-btn" type="button" title="编辑" @click="openEdit(child)">
                  <el-icon><Edit /></el-icon>
                </button>
                <button class="icon-btn icon-btn--danger" type="button" title="删除" @click="removeCategory(child)">
                  <el-icon><Delete /></el-icon>
                </button>
              </div>
            </div>
            <div v-if="node.children.length === 0" class="tree-hint">暂无二级分类</div>
          </div>
        </div>
      </template>

      <div v-if="!keyword.trim() || '未分类'.includes(keyword.trim())" class="tree-row tree-row--system">
        <span class="expand-placeholder" />
        <span class="handle-placeholder" />
        <el-icon class="folder" :size="18"><Folder /></el-icon>
        <span class="name">未分类</span>
        <span class="count">({{ uncategorizedCount }})</span>
        <span class="system-tag">系统</span>
      </div>
    </div>

    <template #footer>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="formVisible"
    :title="formTitle"
    width="420px"
    append-to-body
    destroy-on-close
    @closed="resetForm"
  >
    <el-form ref="formRef" :model="form" :rules="formRules" label-position="top" @submit.prevent>
      <el-form-item label="分类名称" prop="categoryName">
        <el-input
          v-model="form.categoryName"
          maxlength="64"
          show-word-limit
          placeholder="请输入分类名称"
        />
      </el-form-item>
      <el-form-item label="分类图标（可选）">
        <el-input v-model="form.categoryIcon" maxlength="256" placeholder="例如：📁 或图标地址" />
      </el-form-item>
      <el-form-item v-if="form.mode === 'level2'" label="所属一级分类" prop="parentId">
        <el-select v-model="form.parentId" placeholder="请选择一级分类" style="width: 100%">
          <el-option
            v-for="item in level1Options"
            :key="item.id"
            :label="item.categoryName"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  ArrowDown,
  ArrowRight,
  Delete,
  Edit,
  Folder,
  FolderOpened,
  Plus,
  Search,
  Star,
  StarFilled,
} from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useBookmarkStore } from '@/stores/bookmark'
import type { Category } from '@/types'

type TreeNode = Category & { children: Category[] }

const props = defineProps<{
  visible: boolean
  categories: Category[]
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'changed'): void
}>()

const store = useBookmarkStore()

const keyword = ref('')
const localCategories = ref<Category[]>([])
const collapsed = ref<Record<number, boolean>>({})
const dragState = ref<{ type: 'l1' | 'l2'; id: number; parentId?: number } | null>(null)
const savingSort = ref(false)

const formVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  id: null as number | null,
  mode: 'level1' as 'level1' | 'level2',
  categoryName: '',
  categoryIcon: '',
  parentId: null as number | null,
})

const formRules: FormRules = {
  categoryName: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 64, message: '分类名称不能超过 64 个字符', trigger: 'blur' },
  ],
  parentId: [
    {
      validator: (_rule, value, callback) => {
        if (form.mode === 'level2' && !value) {
          callback(new Error('请选择所属一级分类'))
          return
        }
        callback()
      },
      trigger: 'change',
    },
  ],
}

const formTitle = computed(() => {
  if (form.id) {
    return form.mode === 'level1' ? '编辑一级分类' : '编辑二级分类'
  }
  return form.mode === 'level1' ? '新增一级分类' : '新增二级分类'
})

const level1Options = computed(() =>
  localCategories.value
    .filter((item) => !item.parentId || item.parentId === 0)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id),
)

function childrenOf(parentId: number) {
  return localCategories.value
    .filter((item) => item.parentId === parentId)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
}

const tree = computed<TreeNode[]>(() =>
  level1Options.value.map((item) => ({
    ...item,
    children: childrenOf(item.id),
  })),
)

const filteredTree = computed<TreeNode[]>(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return tree.value
  return tree.value
    .map((node) => {
      const selfMatch = node.categoryName.toLowerCase().includes(q)
      const matchedChildren = node.children.filter((child) =>
        child.categoryName.toLowerCase().includes(q),
      )
      if (selfMatch) {
        return { ...node, children: node.children }
      }
      if (matchedChildren.length > 0) {
        return { ...node, children: matchedChildren }
      }
      return null
    })
    .filter((item): item is TreeNode => !!item)
})

function countCategory(categoryId: number) {
  return store.websites.filter((item) => item.categoryId === categoryId).length
}

function countLevel1(level1Id: number) {
  const childIds = new Set(childrenOf(level1Id).map((item) => item.id))
  return store.websites.filter((item) => {
    if (!item.categoryId) return false
    return item.categoryId === level1Id || childIds.has(item.categoryId)
  }).length
}

const uncategorizedCount = computed(
  () => store.websites.filter((item) => !item.categoryId).length,
)

function isExpanded(id: number) {
  // 搜索时强制展开匹配父级
  if (keyword.value.trim()) return true
  return !collapsed.value[id]
}

function toggleExpand(id: number) {
  collapsed.value = {
    ...collapsed.value,
    [id]: !collapsed.value[id],
  }
}

function syncLocal() {
  localCategories.value = props.categories.map((item) => ({
    ...item,
    categoryIcon: item.categoryIcon || '',
  }))
}

watch(
  () => [props.visible, props.categories] as const,
  ([visible]) => {
    if (visible) {
      syncLocal()
      keyword.value = ''
    }
  },
  { immediate: true, deep: true },
)

function openCreateLevel1() {
  form.id = null
  form.mode = 'level1'
  form.categoryName = ''
  form.categoryIcon = ''
  form.parentId = null
  formVisible.value = true
}

function openCreateLevel2(parentId: number) {
  form.id = null
  form.mode = 'level2'
  form.categoryName = ''
  form.categoryIcon = ''
  form.parentId = parentId
  formVisible.value = true
  collapsed.value = { ...collapsed.value, [parentId]: false }
}

function openEdit(item: Category) {
  const isLevel2 = !!(item.parentId && item.parentId > 0)
  form.id = item.id
  form.mode = isLevel2 ? 'level2' : 'level1'
  form.categoryName = item.categoryName
  form.categoryIcon = item.categoryIcon || ''
  form.parentId = isLevel2 ? item.parentId : null
  formVisible.value = true
}

function resetForm() {
  form.id = null
  form.categoryName = ''
  form.categoryIcon = ''
  form.parentId = null
  formRef.value?.clearValidate()
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || saving.value) return
  saving.value = true
  try {
    const name = form.categoryName.trim()
    const icon = form.categoryIcon.trim() || undefined
    if (form.id) {
      const parentId = form.mode === 'level2' ? form.parentId : 0
      await store.updateCategory(form.id, name, icon, parentId)
      ElMessage.success('分类已更新')
    } else if (form.mode === 'level1') {
      await store.createCategory(name, icon, 0)
      ElMessage.success('一级分类已创建')
    } else {
      await store.createCategory(name, icon, form.parentId)
      ElMessage.success('二级分类已创建')
    }
    formVisible.value = false
    emit('changed')
  } catch {
    // 错误由 request 拦截器提示，保留表单
  } finally {
    saving.value = false
  }
}

async function removeCategory(item: Category) {
  const isLevel1 = !item.parentId || item.parentId === 0
  const childCount = isLevel1 ? childrenOf(item.id).length : 0
  const siteCount = isLevel1 ? countLevel1(item.id) : countCategory(item.id)

  if (siteCount > 0) {
    await ElMessageBox.alert(
      `「${item.categoryName}」下还有 ${siteCount} 个网址，请先移动或删除这些网址后再删除分类。`,
      '无法删除分类',
      { type: 'warning', confirmButtonText: '知道了' },
    )
    return
  }

  let message = `确认删除「${item.categoryName}」吗？删除后不可恢复。`
  if (isLevel1 && childCount > 0) {
    message += `\n其下 ${childCount} 个空的二级分类将一并删除。`
  }

  try {
    await ElMessageBox.confirm(message, '删除分类', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }

  await store.removeCategory(item.id)
  ElMessage.success('分类已删除')
  emit('changed')
}

function onDragStart(type: 'l1' | 'l2', id: number, parentId?: number) {
  dragState.value = { type, id, parentId }
}

function onDragEnd() {
  dragState.value = null
}

function onDragOver(event: DragEvent, _type: 'l1' | 'l2', _id: number, _parentId?: number) {
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
}

async function persistSortOrder() {
  if (savingSort.value) return
  const ids: number[] = []
  for (const parent of level1Options.value) {
    ids.push(parent.id)
    for (const child of childrenOf(parent.id)) {
      ids.push(child.id)
    }
  }
  savingSort.value = true
  try {
    await store.sortCategories(ids)
    emit('changed')
  } catch {
    syncLocal()
    ElMessage.error('排序保存失败，已恢复原顺序')
  } finally {
    savingSort.value = false
  }
}

async function onDropLevel1(targetId: number) {
  if (!dragState.value) return

  // 二级拖到一级：调整所属一级分类
  if (dragState.value.type === 'l2') {
    const childId = dragState.value.id
    const child = localCategories.value.find((item) => item.id === childId)
    if (!child || child.parentId === targetId) {
      dragState.value = null
      return
    }
    try {
      await store.updateCategory(
        child.id,
        child.categoryName,
        child.categoryIcon || undefined,
        targetId,
      )
      ElMessage.success('已调整所属分类')
      collapsed.value = { ...collapsed.value, [targetId]: false }
      emit('changed')
    } catch {
      syncLocal()
    } finally {
      dragState.value = null
    }
    return
  }

  if (dragState.value.type !== 'l1' || dragState.value.id === targetId) {
    dragState.value = null
    return
  }

  const list = [...level1Options.value]
  const from = list.findIndex((item) => item.id === dragState.value!.id)
  const to = list.findIndex((item) => item.id === targetId)
  if (from < 0 || to < 0) {
    dragState.value = null
    return
  }
  const snapshot = localCategories.value.map((item) => ({ ...item }))
  const [moved] = list.splice(from, 1)
  list.splice(to, 0, moved)
  list.forEach((item, index) => {
    const target = localCategories.value.find((c) => c.id === item.id)
    if (target) target.sortOrder = index
  })
  dragState.value = null
  try {
    await persistSortOrder()
  } catch {
    localCategories.value = snapshot
  }
}

async function onDropLevel2(parentId: number, targetId: number) {
  if (!dragState.value || dragState.value.type !== 'l2') {
    dragState.value = null
    return
  }

  // 从其他一级拖入当前二级列表：先改父级再排序
  if (dragState.value.parentId !== parentId) {
    const child = localCategories.value.find((item) => item.id === dragState.value!.id)
    if (!child) {
      dragState.value = null
      return
    }
    try {
      await store.updateCategory(
        child.id,
        child.categoryName,
        child.categoryIcon || undefined,
        parentId,
      )
      emit('changed')
    } catch {
      syncLocal()
      dragState.value = null
      return
    }
  }

  if (dragState.value.id === targetId) {
    dragState.value = null
    return
  }

  const list = childrenOf(parentId)
  const from = list.findIndex((item) => item.id === dragState.value!.id)
  const to = list.findIndex((item) => item.id === targetId)
  if (from < 0 || to < 0) {
    dragState.value = null
    return
  }
  const snapshot = localCategories.value.map((item) => ({ ...item }))
  const [moved] = list.splice(from, 1)
  list.splice(to, 0, moved)
  list.forEach((item, index) => {
    const target = localCategories.value.find((c) => c.id === item.id)
    if (target) {
      target.sortOrder = index
      target.parentId = parentId
    }
  })
  dragState.value = null
  try {
    await persistSortOrder()
  } catch {
    localCategories.value = snapshot
  }
}
</script>

<style scoped lang="scss">
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}

.toolbar .el-input {
  flex: 1;
}

.tree-scroll {
  max-height: 460px;
  overflow: auto;
  padding-right: 4px;
  border: 1px solid var(--bm-border);
  border-radius: var(--bm-radius);
  background: var(--bm-surface);
}

.tree-block + .tree-block {
  border-top: 1px solid rgba(220, 225, 232, 0.7);
}

.tree-row {
  display: grid;
  grid-template-columns: 28px 20px 22px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  padding: 6px 10px;
  transition: background 0.15s ease;
}

.tree-row--l2 {
  grid-template-columns: 28px 20px 22px minmax(0, 1fr) auto auto;
  padding-left: 18px;
  background: #fafbfc;
}

.tree-row--system {
  border-top: 1px dashed var(--bm-border);
  color: var(--bm-muted);
  cursor: default;
}

.tree-row:not(.tree-row--system):hover {
  background: var(--bm-primary-soft);
}

.tree-row.is-dragging {
  opacity: 0.45;
}

.expand,
.expand-placeholder {
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--bm-muted);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.expand:hover {
  background: var(--bm-surface);
  color: var(--bm-text);
}

.handle {
  color: var(--bm-muted);
  cursor: grab;
  text-align: center;
  font-size: 0.85rem;
  user-select: none;
}

.handle-placeholder,
.indent {
  width: 20px;
}

.folder {
  color: var(--bm-primary);
  opacity: 0.85;
}

.name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 0.92rem;
  color: var(--bm-text);
}

.tree-row--l1 .name {
  font-weight: 680;
}

.tree-row--l2 .name {
  font-weight: 500;
}

.count {
  color: var(--bm-muted);
  font-size: 0.78rem;
  padding: 0 4px;
  white-space: nowrap;
}

.ops {
  display: flex;
  gap: 2px;
  opacity: 0;
  transition: opacity 0.15s ease;
}

.tree-row:hover .ops,
.tree-row:focus-within .ops {
  opacity: 1;
}

.icon-btn {
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--bm-muted);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.icon-btn:hover {
  background: var(--bm-surface);
  color: var(--bm-text);
}

.icon-btn--danger:hover {
  background: var(--bm-danger-soft);
  color: var(--bm-danger);
}

.system-tag {
  font-size: 0.72rem;
  color: var(--bm-muted);
  border: 1px solid var(--bm-border);
  border-radius: 999px;
  padding: 1px 8px;
}

.tree-hint {
  padding: 6px 16px 12px 72px;
  color: var(--bm-muted);
  font-size: 0.78rem;
}

.empty {
  padding: 24px 0;
}

@media (hover: none) {
  .ops {
    opacity: 1;
  }
}

@media (max-width: 640px) {
  .toolbar {
    flex-direction: column;
  }

  .tree-row--l2 {
    padding-left: 10px;
  }
}
</style>
