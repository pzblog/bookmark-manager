<template>
  <nav class="category-nav" aria-label="一级分类">
    <div class="category-nav__row">
      <button
        type="button"
        class="tab"
        :class="{ 'is-active': modelValue === 'all' }"
        @click="emit('update:modelValue', 'all')"
      >
        全部
      </button>

      <button
        v-for="item in shortcuts"
        :key="item.id"
        type="button"
        class="tab"
        :class="{ 'is-active': modelValue === item.id }"
        draggable="true"
        @dragstart="onShortcutDragStart(item.id)"
        @dragover.prevent
        @drop="onShortcutDrop(item.id)"
        @click="emit('update:modelValue', item.id)"
      >
        {{ item.categoryName }}
      </button>

      <el-popover
        v-if="hasMore || level1List.length > 0"
        v-model:visible="moreOpen"
        placement="bottom-start"
        :width="340"
        trigger="click"
        :teleported="true"
        popper-class="bm-more-popper"
      >
        <template #reference>
          <button
            type="button"
            class="tab tab--more"
            :class="{ 'is-active': moreContainsActive || moreOpen }"
          >
            更多
            <el-icon :size="12" :class="{ 'is-open': moreOpen }"><ArrowDown /></el-icon>
          </button>
        </template>

        <div class="more-panel">
          <header class="more-panel__head">
            <div>
              <strong>全部分类</strong>
              <span>{{ level1List.length }} 个一级分类</span>
            </div>
            <p>点星标可固定到导航栏</p>
          </header>

          <el-input
            v-model="moreKeyword"
            clearable
            size="default"
            placeholder="搜索分类名称..."
            :prefix-icon="Search"
            class="more-search"
          />

          <div class="more-scroll">
            <template v-if="favoriteRows.length > 0 && !moreKeyword.trim()">
              <div class="more-section-label">常用</div>
              <div
                v-for="item in favoriteRows"
                :key="`fav-${item.id}`"
                class="more-item"
                :class="{ 'is-active': modelValue === item.id }"
              >
                <button type="button" class="more-item__main" @click="selectFromMore(item.id)">
                  <span class="more-avatar">{{ initialOf(item.categoryName) }}</span>
                  <span class="more-item__text">
                    <span class="more-item__name">{{ item.categoryName }}</span>
                    <span class="more-item__meta">{{ metaOf(item.id) }}</span>
                  </span>
                </button>
                <button
                  type="button"
                  class="star-btn is-on"
                  title="取消常用"
                  @click.stop="store.toggleFavoriteLevel1(item.id)"
                >
                  <el-icon :size="15"><StarFilled /></el-icon>
                </button>
              </div>
            </template>

            <div v-if="otherRows.length > 0" class="more-section-label">
              {{ favoriteRows.length > 0 && !moreKeyword.trim() ? '全部' : '分类列表' }}
            </div>
            <div
              v-for="item in otherRows"
              :key="item.id"
              class="more-item"
              :class="{ 'is-active': modelValue === item.id }"
            >
              <button type="button" class="more-item__main" @click="selectFromMore(item.id)">
                <span class="more-avatar">{{ initialOf(item.categoryName) }}</span>
                <span class="more-item__text">
                  <span class="more-item__name">{{ item.categoryName }}</span>
                  <span class="more-item__meta">{{ metaOf(item.id) }}</span>
                </span>
              </button>
              <button
                type="button"
                class="star-btn"
                :class="{ 'is-on': store.isFavoriteLevel1(item.id) }"
                :title="store.isFavoriteLevel1(item.id) ? '取消常用' : '设为常用'"
                @click.stop="store.toggleFavoriteLevel1(item.id)"
              >
                <el-icon :size="15">
                  <StarFilled v-if="store.isFavoriteLevel1(item.id)" />
                  <Star v-else />
                </el-icon>
              </button>
            </div>

            <div v-if="filteredMoreList.length === 0" class="more-empty">没有匹配的分类</div>
          </div>
        </div>
      </el-popover>
    </div>
  </nav>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowDown, Search, Star, StarFilled } from '@element-plus/icons-vue'
import { useBookmarkStore } from '@/stores/bookmark'
import type { Category, Level1Filter } from '@/types'

const props = defineProps<{
  modelValue: Level1Filter
  categories: Category[]
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: Level1Filter): void
}>()

const store = useBookmarkStore()
const moreKeyword = ref('')
const moreOpen = ref(false)
const dragShortcutId = ref<number | null>(null)

const level1List = computed(() =>
  props.categories
    .filter((item) => !item.parentId || item.parentId === 0)
    .slice()
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id),
)

const shortcuts = computed(() => store.shortcutLevel1Categories)

const hasMore = computed(() => store.moreLevel1Categories.length > 0 || level1List.value.length > 0)

const moreContainsActive = computed(
  () =>
    typeof props.modelValue === 'number' &&
    !shortcuts.value.some((item) => item.id === props.modelValue),
)

const filteredMoreList = computed(() => {
  const q = moreKeyword.value.trim().toLowerCase()
  const list = level1List.value
  if (!q) return list
  return list.filter((item) => item.categoryName.toLowerCase().includes(q))
})

const favoriteRows = computed(() => {
  if (moreKeyword.value.trim()) return []
  const map = new Map(filteredMoreList.value.map((item) => [item.id, item]))
  return store.favoriteLevel1Ids
    .map((id) => map.get(id))
    .filter((item): item is Category => !!item)
})

const otherRows = computed(() => {
  if (moreKeyword.value.trim()) return filteredMoreList.value
  const favSet = new Set(store.favoriteLevel1Ids)
  return filteredMoreList.value.filter((item) => !favSet.has(item.id))
})

/** 一级分类：子类数 / 网址数，避免列表里反复扫全表 */
const level1MetaMap = computed(() => {
  const childMap = new Map<number, number>()
  for (const item of props.categories) {
    if (item.parentId && item.parentId > 0) {
      childMap.set(item.parentId, (childMap.get(item.parentId) || 0) + 1)
    }
  }

  const siteMap = new Map<number, number>()
  for (const website of store.websites) {
    const category = store.categoryById(website.categoryId)
    if (!category) continue
    const level1Id = category.parentId && category.parentId > 0 ? category.parentId : category.id
    siteMap.set(level1Id, (siteMap.get(level1Id) || 0) + 1)
  }

  const meta = new Map<number, string>()
  for (const item of level1List.value) {
    const childCount = childMap.get(item.id) || 0
    const siteCount = siteMap.get(item.id) || 0
    const parts: string[] = []
    if (childCount > 0) parts.push(`${childCount} 个子类`)
    parts.push(`${siteCount} 个网址`)
    meta.set(item.id, parts.join(' · '))
  }
  return meta
})

function initialOf(name: string) {
  const text = name.trim()
  return text ? text.slice(0, 1).toUpperCase() : '#'
}

function metaOf(level1Id: number) {
  return level1MetaMap.value.get(level1Id) || '0 个网址'
}

function selectFromMore(id: number) {
  emit('update:modelValue', id)
  moreOpen.value = false
  moreKeyword.value = ''
}

function onShortcutDragStart(id: number) {
  dragShortcutId.value = id
}

function onShortcutDrop(targetId: number) {
  if (dragShortcutId.value == null || dragShortcutId.value === targetId) return
  const ids = shortcuts.value.map((item) => item.id)
  const from = ids.indexOf(dragShortcutId.value)
  const to = ids.indexOf(targetId)
  if (from < 0 || to < 0) return
  const next = [...ids]
  const [moved] = next.splice(from, 1)
  next.splice(to, 0, moved)
  const rest = store.favoriteLevel1Ids.filter((id) => !next.includes(id))
  void store.reorderFavorites([...next, ...rest])
  dragShortcutId.value = null
}
</script>

<style scoped lang="scss">
.category-nav {
  margin-bottom: 18px;
  min-width: 0;
}

.category-nav__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.tab {
  flex: 0 0 auto;
  height: 32px;
  padding: 0 12px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: transparent;
  color: var(--bm-text-secondary);
  font-size: 0.84rem;
  font-weight: 520;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}

.tab:hover {
  background: var(--bm-surface);
  color: var(--bm-text);
}

.tab.is-active {
  background: var(--bm-primary-soft);
  color: var(--bm-primary);
  border-color: rgba(37, 107, 99, 0.18);
  font-weight: 650;
}

.tab--more {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.tab--more .el-icon {
  transition: transform 0.18s ease;
}

.tab--more .el-icon.is-open {
  transform: rotate(180deg);
}

.more-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: -4px;
}

.more-panel__head {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 4px 4px 0;
}

.more-panel__head > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.more-panel__head strong {
  font-size: 0.92rem;
  color: var(--bm-text);
}

.more-panel__head span {
  font-size: 0.72rem;
  color: var(--bm-muted);
}

.more-panel__head p {
  margin: 0;
  font-size: 0.72rem;
  color: var(--bm-muted);
}

.more-search {
  width: 100%;
}

.more-scroll {
  max-height: 320px;
  overflow: auto;
  padding-right: 2px;
}

.more-section-label {
  padding: 8px 8px 4px;
  font-size: 0.7rem;
  font-weight: 650;
  color: var(--bm-muted);
  letter-spacing: 0.04em;
}

.more-item {
  display: flex;
  align-items: center;
  gap: 4px;
  border-radius: 10px;
  padding: 2px;
  transition: background 0.15s ease;
}

.more-item:hover {
  background: var(--bm-surface-soft);
}

.more-item.is-active {
  background: var(--bm-primary-soft);
}

.more-item__main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 8px;
  cursor: pointer;
  border-radius: 8px;
}

.more-avatar {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  background: rgba(37, 107, 99, 0.1);
  color: var(--bm-primary);
  font-size: 0.75rem;
  font-weight: 700;
}

.more-item.is-active .more-avatar {
  background: rgba(37, 107, 99, 0.18);
}

.more-item__text {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.more-item__name {
  color: var(--bm-text);
  font-size: 0.86rem;
  font-weight: 560;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.more-item.is-active .more-item__name {
  color: var(--bm-primary);
  font-weight: 650;
}

.more-item__meta {
  color: var(--bm-muted);
  font-size: 0.7rem;
}

.star-btn {
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--bm-muted);
  display: grid;
  place-items: center;
  cursor: pointer;
  flex-shrink: 0;
  margin-right: 2px;
}

.star-btn:hover {
  background: rgba(37, 107, 99, 0.08);
  color: var(--bm-primary);
}

.star-btn.is-on {
  color: #d4a017;
}

.star-btn.is-on:hover {
  color: #b8860b;
}

.more-empty {
  padding: 28px 8px;
  text-align: center;
  color: var(--bm-muted);
  font-size: 0.82rem;
}
</style>

<style lang="scss">
.bm-more-popper.el-popover.el-popper {
  padding: 12px;
  border-radius: 14px;
  border: 1px solid rgba(220, 225, 232, 0.95);
  box-shadow:
    0 12px 32px rgba(28, 39, 49, 0.1),
    0 2px 8px rgba(28, 39, 49, 0.04);
}
</style>
