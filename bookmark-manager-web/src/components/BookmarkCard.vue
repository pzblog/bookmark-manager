<template>
  <article
    class="card"
    :class="{
      'is-dragging': isDragging,
      'is-drop-before': dropEdge === 'before',
      'is-drop-after': dropEdge === 'after',
      'is-pinned': website.isPinned === 1,
    }"
    @click="openSite"
  >
    <div v-if="dropEdge === 'before'" class="drop-hint drop-hint--before">放到这里</div>
    <div v-if="dropEdge === 'after'" class="drop-hint drop-hint--after">放到这里</div>

    <div class="card__icon">
      <img
        :src="resolveFaviconUrl(website.faviconUrl)"
        :alt="website.websiteName"
        @error="onFaviconError"
      />
    </div>

    <div class="card__main">
      <h3>{{ website.websiteName }}</h3>
      <p class="domain">{{ website.websiteDomain || website.websiteUrl }}</p>
      <span v-if="website.isPinned === 1" class="pin-badge">已置顶</span>
    </div>

    <div class="card__actions" @click.stop>
      <el-dropdown trigger="click" @command="onCommand">
        <button class="icon-btn" type="button" title="更多操作" aria-label="更多操作">
          <el-icon><MoreFilled /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="edit">编辑网站</el-dropdown-item>
            <el-dropdown-item command="pin">
              {{ website.isPinned === 1 ? '取消置顶' : '置顶网站' }}
            </el-dropdown-item>
            <el-dropdown-item command="move">移动分类</el-dropdown-item>
            <el-dropdown-item divided command="delete">删除网站</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <button
        class="drag-handle"
        type="button"
        title="按住拖动排序"
        aria-label="拖动排序"
        draggable="true"
        @dragstart="onDragStart"
        @dragend="onDragEnd"
      >
        <el-icon :size="14"><Rank /></el-icon>
      </button>
    </div>
  </article>
</template>

<script setup lang="ts">
import { MoreFilled, Rank } from '@element-plus/icons-vue'
import type { Website } from '@/types'
import { beginBookmarkDrag, endBookmarkDrag } from '@/utils/bookmarkDrag'
import { onFaviconError, resolveFaviconUrl } from '@/utils/favicon'

const props = defineProps<{
  website: Website
  groupKey: string
  isDragging?: boolean
  dropEdge?: 'before' | 'after' | null
}>()

const emit = defineEmits<{
  (e: 'edit', website: Website): void
  (e: 'delete', website: Website): void
  (e: 'toggle-pin', website: Website): void
  (e: 'move', website: Website): void
  (e: 'drag-start', websiteId: number): void
  (e: 'drag-end'): void
}>()

function openSite() {
  window.open(props.website.websiteUrl, '_blank', 'noopener,noreferrer')
}

function onCommand(command: string) {
  if (command === 'edit') emit('edit', props.website)
  if (command === 'delete') emit('delete', props.website)
  if (command === 'pin') emit('toggle-pin', props.website)
  if (command === 'move') emit('move', props.website)
}

function onDragStart(event: DragEvent) {
  beginBookmarkDrag({ groupKey: props.groupKey, websiteId: props.website.id })
  const payload = JSON.stringify({ groupKey: props.groupKey, id: props.website.id })
  event.dataTransfer?.setData('text/plain', payload)
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.dropEffect = 'move'
  }
  emit('drag-start', props.website.id)
}

function onDragEnd() {
  endBookmarkDrag()
  emit('drag-end')
}
</script>

<style scoped lang="scss">
.card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 72px;
  max-width: 100%;
  padding: 12px 10px 12px 14px;
  background: var(--bm-surface);
  border: 1px solid var(--bm-border);
  border-radius: var(--bm-radius);
  box-shadow: var(--bm-shadow);
  cursor: pointer;
  transition:
    transform 0.16s ease,
    box-shadow 0.16s ease,
    border-color 0.16s ease,
    opacity 0.16s ease;
}

.card:hover {
  transform: translateY(-2px);
  border-color: rgba(37, 107, 99, 0.28);
  box-shadow: var(--bm-shadow-hover);
}

.card:hover .card__actions {
  opacity: 1;
}

.card.is-dragging {
  opacity: 0.4;
  border-style: dashed;
}

.card.is-drop-before,
.card.is-drop-after {
  border-color: var(--bm-primary);
  box-shadow: 0 0 0 2px rgba(37, 107, 99, 0.18);
}

.card.is-pinned {
  border-color: rgba(37, 107, 99, 0.24);
}

.drop-hint {
  position: absolute;
  left: 10px;
  z-index: 2;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--bm-primary);
  color: #fff;
  font-size: 0.68rem;
  font-weight: 600;
  pointer-events: none;
  white-space: nowrap;
}

.drop-hint--before {
  top: -10px;
}

.drop-hint--after {
  bottom: -10px;
}

.card__icon {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
}

.card__icon img {
  width: 36px;
  height: 36px;
  border-radius: 9px;
  object-fit: contain;
  background: var(--bm-surface-soft);
  border: 1px solid var(--bm-border);
}

.card__main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.card h3 {
  margin: 0;
  font-size: 0.92rem;
  font-weight: 650;
  line-height: 1.35;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  word-break: break-word;
}

.domain {
  margin: 0;
  color: var(--bm-muted);
  font-size: 0.74rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pin-badge {
  align-self: flex-start;
  margin-top: 2px;
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--bm-primary-soft);
  color: var(--bm-primary);
  font-size: 0.66rem;
}

.card__actions {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  flex-shrink: 0;
  opacity: 0.22;
  transition: opacity 0.15s ease;
}

.icon-btn,
.drag-handle {
  border: 0;
  background: transparent;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  color: var(--bm-muted);
  display: grid;
  place-items: center;
}

.icon-btn {
  cursor: pointer;
}

.drag-handle {
  cursor: move;
}

.icon-btn:hover,
.drag-handle:hover {
  background: var(--bm-surface-soft);
  color: var(--bm-text);
}

.drag-handle:hover {
  background: var(--bm-primary-soft);
  color: var(--bm-primary);
}

@media (hover: none) {
  .card__actions {
    opacity: 0.75;
  }
}
</style>
