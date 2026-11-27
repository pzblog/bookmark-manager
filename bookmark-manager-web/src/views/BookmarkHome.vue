<template>
  <div class="home">
    <div v-if="store.loading" class="state">
      <el-skeleton animated :rows="6" />
    </div>

    <div v-else-if="store.websites.length === 0 && hasKeyword" class="empty">
      <h3>没有找到匹配的网站</h3>
      <p>试试更换关键词，或清空搜索查看全部内容。</p>
    </div>

    <div v-else-if="store.websites.length === 0" class="empty">
      <h3>还没有收藏任何网站</h3>
      <p>添加常用网址，或从 Chrome 导入书签，快速搭建个人导航。</p>
      <el-button type="primary" @click="emit('open-create')">添加网址</el-button>
    </div>

    <div v-else-if="store.groupedWebsites.length === 0" class="empty">
      <h3>该分类下暂无网站</h3>
      <p>可以添加网址到当前分类，或切换到其他分类查看。</p>
      <el-button type="primary" @click="emit('open-create')">添加网址</el-button>
    </div>

    <template v-else>
      <CategoryGroup
        v-for="group in store.groupedWebsites"
        :key="group.key"
        :group="group"
        @edit="actions.openEdit"
        @delete="actions.removeWebsite"
        @toggle-pin="actions.togglePin"
        @move="actions.openMove"
        @reorder="actions.reorder"
      />
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, inject } from 'vue'
import CategoryGroup from '@/components/CategoryGroup.vue'
import { useBookmarkStore } from '@/stores/bookmark'
import type { Website } from '@/types'

const emit = defineEmits<{
  (e: 'open-create'): void
}>()

const store = useBookmarkStore()
const hasKeyword = computed(() => !!store.keyword.trim())

type HomeActions = {
  openEdit: (website: Website) => void
  removeWebsite: (website: Website) => Promise<void>
  togglePin: (website: Website) => Promise<void>
  openMove: (website: Website) => void
  reorder: (groupKey: string, fromId: number, insertBeforeIndex: number) => Promise<void>
}

const actions = inject<HomeActions>('bookmarkHomeActions', {
  openEdit: () => undefined,
  removeWebsite: async () => undefined,
  togglePin: async () => undefined,
  openMove: () => undefined,
  reorder: async () => undefined,
})
</script>

<style scoped lang="scss">
.home {
  display: flex;
  flex-direction: column;
}

.state {
  padding: 12px 0;
}

.empty {
  display: grid;
  justify-items: center;
  text-align: center;
  gap: 8px;
  padding: 80px 16px;
  border: 1px dashed var(--bm-border);
  border-radius: var(--bm-radius-lg);
  background: rgba(255, 255, 255, 0.55);
}

.empty h3 {
  margin: 0;
  font-size: 1.15rem;
}

.empty p {
  margin: 0 0 8px;
  color: var(--bm-muted);
  max-width: 420px;
}
</style>
