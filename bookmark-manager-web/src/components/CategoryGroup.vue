<template>
  <section class="group" :class="{ 'group--flat': isFlat, 'is-sorting': draggingId != null }">
    <header v-if="!isFlat" class="group__head" @click="store.toggleGroup(group.key)">
      <button class="toggle" type="button" :aria-expanded="!collapsed">
        <el-icon :size="14">
          <ArrowRight v-if="collapsed" />
          <ArrowDown v-else />
        </el-icon>
      </button>
      <h2 class="path">
        <template v-if="group.pathParts.length > 1">
          <span class="path__l1">{{ group.pathParts[0] }}</span>
          <span class="path__sep">/</span>
          <span class="path__l2">{{ group.pathParts.slice(1).join(' / ') }}</span>
        </template>
        <span v-else class="path__single">{{ group.pathParts[0] }}</span>
      </h2>
      <span class="count">{{ group.websites.length }} 个网站</span>
    </header>

    <div v-show="isFlat || !collapsed" class="group__body">
      <p v-if="draggingId != null" class="sort-tip">松开鼠标放到高亮位置完成排序</p>
      <div
        ref="gridRef"
        class="grid"
        :class="{ 'is-sorting': draggingId != null }"
        @dragover="onGridDragOver"
        @drop="onGridDrop"
        @dragleave="onGridDragLeave"
      >
        <div
          v-for="(item, index) in group.websites"
          :key="item.id"
          class="cell"
          :data-index="index"
        >
          <BookmarkCard
            :website="item"
            :group-key="group.key"
            :is-dragging="draggingId === item.id"
            :drop-edge="dropEdgeFor(index)"
            @edit="emit('edit', $event)"
            @delete="emit('delete', $event)"
            @toggle-pin="emit('toggle-pin', $event)"
            @move="emit('move', $event)"
            @drag-start="onDragStart"
            @drag-end="onDragEnd"
          />
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowDown, ArrowRight } from '@element-plus/icons-vue'
import BookmarkCard from '@/components/BookmarkCard.vue'
import { useBookmarkStore } from '@/stores/bookmark'
import type { Website, WebsiteGroup } from '@/types'
import { endBookmarkDrag, getBookmarkDrag } from '@/utils/bookmarkDrag'

const props = defineProps<{
  group: WebsiteGroup
}>()

const emit = defineEmits<{
  (e: 'edit', website: Website): void
  (e: 'delete', website: Website): void
  (e: 'toggle-pin', website: Website): void
  (e: 'move', website: Website): void
  /** insertBeforeIndex：插入到该下标之前；等于 length 表示移到末尾 */
  (e: 'reorder', groupKey: string, fromId: number, insertBeforeIndex: number): void
}>()

const store = useBookmarkStore()
const gridRef = ref<HTMLElement | null>(null)
const draggingId = ref<number | null>(null)
/** 插入到该下标之前；null 表示暂无有效落点 */
const dropIndex = ref<number | null>(null)

const isFlat = computed(() => props.group.pathParts.length === 0)
const collapsed = computed(() => store.isGroupCollapsed(props.group.key))

function dropEdgeFor(index: number): 'before' | 'after' | null {
  if (dropIndex.value == null || draggingId.value == null) return null
  if (dropIndex.value === index) return 'before'
  if (dropIndex.value === props.group.websites.length && index === props.group.websites.length - 1) {
    return 'after'
  }
  return null
}

function onDragStart(websiteId: number) {
  draggingId.value = websiteId
  dropIndex.value = null
}

function onDragEnd() {
  draggingId.value = null
  dropIndex.value = null
  endBookmarkDrag()
}

function isSameGroupDrag() {
  const drag = getBookmarkDrag()
  return !!drag && drag.groupKey === props.group.key
}

function resolveInsertIndex(clientX: number, clientY: number): number | null {
  const grid = gridRef.value
  if (!grid) return null
  const cells = Array.from(grid.querySelectorAll<HTMLElement>('.cell'))
  if (cells.length === 0) return 0

  let bestIndex = cells.length
  let bestDist = Number.POSITIVE_INFINITY

  cells.forEach((cell, index) => {
    const rect = cell.getBoundingClientRect()
    const cx = rect.left + rect.width / 2
    const cy = rect.top + rect.height / 2
    const dist = (clientX - cx) ** 2 + (clientY - cy) ** 2
    if (dist < bestDist) {
      bestDist = dist
      // 落在卡片左/上半部：插到该卡片前；右/下半部：插到其后
      const before =
        clientX < cx || (Math.abs(clientX - cx) < rect.width * 0.15 && clientY < cy)
      bestIndex = before ? index : index + 1
    }
  })

  return bestIndex
}

function onGridDragOver(event: DragEvent) {
  if (!isSameGroupDrag()) {
    if (event.dataTransfer) event.dataTransfer.dropEffect = 'none'
    dropIndex.value = null
    return
  }
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  dropIndex.value = resolveInsertIndex(event.clientX, event.clientY)
}

function onGridDragLeave(event: DragEvent) {
  const grid = gridRef.value
  if (!grid) return
  const related = event.relatedTarget as Node | null
  if (related && grid.contains(related)) return
  dropIndex.value = null
}

function onGridDrop(event: DragEvent) {
  event.preventDefault()
  const drag = getBookmarkDrag()
  if (!drag || drag.groupKey !== props.group.key) {
    onDragEnd()
    return
  }
  const insertBefore =
    dropIndex.value ?? resolveInsertIndex(event.clientX, event.clientY) ?? props.group.websites.length
  const fromId = drag.websiteId
  onDragEnd()
  emit('reorder', props.group.key, fromId, insertBefore)
}
</script>

<style scoped lang="scss">
.group {
  margin-bottom: 22px;
}

.group--flat {
  margin-bottom: 18px;
}

.group.is-sorting {
  cursor: move;
}

.group__head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  cursor: pointer;
  user-select: none;
  min-width: 0;
}

.toggle {
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--bm-muted);
  display: grid;
  place-items: center;
  cursor: pointer;
  flex-shrink: 0;
}

.toggle:hover {
  background: var(--bm-surface);
  color: var(--bm-text);
}

.path {
  margin: 0;
  min-width: 0;
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 0.98rem;
  line-height: 1.4;
}

.path__l1 {
  font-weight: 600;
  color: var(--bm-muted);
}

.path__sep {
  color: var(--bm-muted);
  font-weight: 400;
  opacity: 0.7;
}

.path__l2 {
  font-weight: 650;
  color: var(--bm-text);
}

.path__single {
  font-weight: 650;
  color: var(--bm-text);
}

.count {
  margin-left: auto;
  color: var(--bm-muted);
  font-size: 0.76rem;
  flex-shrink: 0;
  white-space: nowrap;
}

.sort-tip {
  margin: 0 0 10px;
  color: var(--bm-primary);
  font-size: 0.8rem;
  font-weight: 600;
}

.grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.grid.is-sorting {
  cursor: move;
  min-height: 40px;
}

.cell {
  min-width: 0;
}

@media (min-width: 1440px) {
  .grid {
    grid-template-columns: repeat(5, minmax(0, 1fr));
  }
}

@media (max-width: 1199px) {
  .grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 767px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 480px) {
  .grid {
    grid-template-columns: 1fr;
  }

  .count {
    display: none;
  }
}
</style>
