<template>
  <el-dropdown trigger="click" @command="onCommand">
    <button class="user-btn" type="button">
      <span class="avatar">{{ initials }}</span>
      <span class="name">{{ displayName }}</span>
      <el-icon><ArrowDown /></el-icon>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item command="profile">编辑资料</el-dropdown-item>
        <el-dropdown-item command="password">修改密码</el-dropdown-item>
        <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const emit = defineEmits<{
  (e: 'profile'): void
  (e: 'password'): void
  (e: 'logout'): void
}>()

const userStore = useUserStore()

const displayName = computed(() => userStore.user?.nickname || userStore.user?.email || '用户')

const initials = computed(() => {
  const name = displayName.value.trim()
  return name ? name.slice(0, 1).toUpperCase() : '用'
})

function onCommand(command: string) {
  if (command === 'profile') emit('profile')
  if (command === 'password') emit('password')
  if (command === 'logout') emit('logout')
}
</script>

<style scoped lang="scss">
.user-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  padding: 0 10px 0 6px;
  border-radius: 999px;
  border: 1px solid var(--bm-border);
  background: var(--bm-surface);
  cursor: pointer;
  color: var(--bm-text);
}

.user-btn:hover {
  border-color: rgba(37, 107, 99, 0.35);
}

.avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: var(--bm-primary-soft);
  color: var(--bm-primary);
  font-size: 0.78rem;
  font-weight: 700;
}

.name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 0.86rem;
}

@media (max-width: 640px) {
  .name {
    display: none;
  }
}
</style>
