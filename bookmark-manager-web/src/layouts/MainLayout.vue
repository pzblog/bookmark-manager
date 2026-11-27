<template>
  <div class="shell">
    <header class="brand-bar">
      <div class="brand-bar__inner">
        <div class="brand">
          <div class="brand__logo" aria-hidden="true">
            <svg viewBox="0 0 32 32" width="26" height="26" fill="none">
              <path
                d="M9 5.5h14c1.1 0 2 .9 2 2v18.4c0 .62-.7.98-1.2.62L16 20.2 8.2 26.52c-.5.36-1.2 0-1.2-.62V7.5c0-1.1.9-2 2-2z"
                fill="currentColor"
              />
            </svg>
          </div>
          <div class="brand__text">
            <strong>网址收藏</strong>
            <span>Bookmark Manager</span>
          </div>
        </div>

        <div class="brand-bar__actions">
          <el-button @click="importVisible = true">导入书签</el-button>
          <el-button plain @click="categoryVisible = true">分类管理</el-button>
          <UserMenu @profile="openProfile" @password="openPassword" @logout="logout" />
        </div>
      </div>
    </header>

    <div class="page">
      <section class="search-row">
        <BookmarkSearch v-model="bookmarkStore.keyword" @search="onSearch" />
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>
          添加网址
        </el-button>
      </section>

      <CategoryNav
        :model-value="activeLevel1"
        :categories="bookmarkStore.categories"
        @update:model-value="onSelectLevel1"
      />

      <main class="content">
        <router-view v-slot="{ Component }">
          <component :is="Component" @open-create="openCreate" />
        </router-view>
      </main>
    </div>

    <BookmarkDialog
      v-model:visible="bookmarkVisible"
      :categories="bookmarkStore.categories"
      :editing="editing"
      :default-category-id="defaultCategoryId"
      @submit="saveWebsite"
    />

    <CategoryDialog
      v-model:visible="categoryVisible"
      :categories="bookmarkStore.categories"
      @changed="onCategoryChanged"
    />

    <ImportDialog v-model:visible="importVisible" @done="onImportDone" />

    <MoveCategoryDialog
      v-model:visible="moveVisible"
      :website="movingWebsite"
      :categories="bookmarkStore.categories"
      @confirm="onMoveConfirm"
    />

    <el-dialog v-model="profileVisible" title="编辑资料" width="460px" destroy-on-close>
      <el-form label-position="top" class="profile-form">
        <el-form-item label="邮箱">
          <div class="readonly-row">
            <el-input :model-value="profileEmail" disabled />
            <el-tag size="small" :type="profileEmailVerified ? 'success' : 'info'" effect="plain">
              {{ profileEmailVerified ? '已验证' : '未验证' }}
            </el-tag>
          </div>
          <p class="field-hint">邮箱用于登录，不可修改</p>
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="nickname" maxlength="64" show-word-limit placeholder="请输入昵称" />
        </el-form-item>
        <el-form-item label="注册时间">
          <el-input :model-value="profileCreateTime" disabled />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="passwordVisible"
      title="修改密码"
      width="420px"
      destroy-on-close
      @closed="resetPasswordForm"
    >
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-position="top">
        <el-form-item label="当前密码" prop="oldPassword">
          <el-input
            v-model="passwordForm.oldPassword"
            type="password"
            show-password
            placeholder="请输入当前密码"
          />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="passwordForm.newPassword"
            type="password"
            show-password
            placeholder="至少 8 位，含字母和数字"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input
            v-model="passwordForm.confirmPassword"
            type="password"
            show-password
            placeholder="再次输入新密码"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingPassword" @click="savePassword">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, provide, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage, ElMessageBox } from 'element-plus'
import BookmarkDialog from '@/components/BookmarkDialog.vue'
import BookmarkSearch from '@/components/BookmarkSearch.vue'
import CategoryDialog from '@/components/CategoryDialog.vue'
import CategoryNav from '@/components/CategoryNav.vue'
import ImportDialog from '@/components/ImportDialog.vue'
import MoveCategoryDialog from '@/components/MoveCategoryDialog.vue'
import UserMenu from '@/components/UserMenu.vue'
import { changePasswordApi, getProfileApi, updateProfileApi } from '@/api/user'
import { useBookmarkStore } from '@/stores/bookmark'
import { useUserStore } from '@/stores/user'
import type { Level1Filter, Website, WebsiteForm } from '@/types'

const router = useRouter()
const userStore = useUserStore()
const bookmarkStore = useBookmarkStore()

const bookmarkVisible = ref(false)
const categoryVisible = ref(false)
const profileVisible = ref(false)
const passwordVisible = ref(false)
const editing = ref<Website | null>(null)
const importVisible = ref(false)
const moveVisible = ref(false)
const movingWebsite = ref<Website | null>(null)
const nickname = ref('')
const profileEmail = ref('')
const profileEmailVerified = ref(false)
const profileCreateTime = ref('')
const savingProfile = ref(false)
const savingPassword = ref(false)
const passwordFormRef = ref<FormInstance>()
const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})
const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, max: 64, message: '新密码长度需为 8-64 位', trigger: 'blur' },
    {
      pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/,
      message: '新密码需同时包含字母和数字',
      trigger: 'blur',
    },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur',
    },
  ],
}

/**
 * 搜索时内容按全局结果展示，导航高亮「全部」；
 * 清空搜索后 selectedLevel1Id 仍保留，自动恢复此前分类。
 */
const activeLevel1 = computed<Level1Filter>(() =>
  bookmarkStore.isSearching ? 'all' : bookmarkStore.selectedLevel1Id,
)

const defaultCategoryId = computed(() => {
  const id = bookmarkStore.selectedLevel1Id
  return typeof id === 'number' ? id : null
})

provide('bookmarkHomeActions', {
  openEdit,
  removeWebsite,
  togglePin,
  openMove,
  reorder,
})

onMounted(async () => {
  try {
    await userStore.fetchMe()
  } catch {
    // handled by interceptor
  }
  await bookmarkStore.refreshAll()
})

async function onSearch() {
  await bookmarkStore.search()
}

async function onSelectLevel1(value: Level1Filter) {
  await bookmarkStore.selectLevel1(value)
}

function openCreate() {
  editing.value = null
  bookmarkVisible.value = true
}

function openEdit(website: Website) {
  editing.value = website
  bookmarkVisible.value = true
}

async function saveWebsite(form: WebsiteForm) {
  await bookmarkStore.saveWebsite(form)
  ElMessage.success(form.id ? '网址已更新' : '网址已添加')
  bookmarkVisible.value = false
}

async function removeWebsite(website: Website) {
  try {
    await ElMessageBox.confirm(`确认删除「${website.websiteName}」吗？此操作不可恢复。`, '删除网址', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  await bookmarkStore.removeWebsite(website.id)
  ElMessage.success('已删除')
}

async function togglePin(website: Website) {
  const pinned = website.isPinned !== 1
  await bookmarkStore.togglePin(website.id, pinned)
  ElMessage.success(pinned ? '已置顶' : '已取消置顶')
}

function openMove(website: Website) {
  movingWebsite.value = website
  moveVisible.value = true
}

async function onMoveConfirm(website: Website, categoryId: number | null) {
  await bookmarkStore.moveWebsite(website, categoryId)
  ElMessage.success('已移动分类')
  moveVisible.value = false
  movingWebsite.value = null
}

async function reorder(groupKey: string, fromId: number, insertBeforeIndex: number) {
  const group = bookmarkStore.groupedWebsites.find((item) => item.key === groupKey)
  if (!group) return

  const ids = group.websites.map((item) => item.id)
  const from = ids.indexOf(fromId)
  if (from < 0) return

  let to = Math.max(0, Math.min(insertBeforeIndex, ids.length))
  // 挪到自己前后原位：无变化
  if (to === from || to === from + 1) return

  const [moved] = ids.splice(from, 1)
  if (from < to) to -= 1
  ids.splice(to, 0, moved)

  try {
    await bookmarkStore.sortWebsitesInGroup(ids)
    ElMessage.success('顺序已更新')
  } catch {
    ElMessage.error('排序失败，请重试')
  }
}

async function onCategoryChanged() {
  // 分类增删改/排序后刷新网站，保证首页分组与数量一致
  await bookmarkStore.loadWebsites({ silent: true })
  await bookmarkStore.loadStats()
}

async function onImportDone() {
  await bookmarkStore.refreshAll()
}

function formatDateTime(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function fillProfileForm(user: { email?: string; nickname?: string; emailVerified?: number; createTime?: string } | null) {
  nickname.value = user?.nickname || ''
  profileEmail.value = user?.email || ''
  profileEmailVerified.value = user?.emailVerified === 1
  profileCreateTime.value = formatDateTime(user?.createTime)
}

async function openProfile() {
  fillProfileForm(userStore.user)
  profileVisible.value = true
  try {
    const profile = await getProfileApi()
    userStore.setUser(profile)
    fillProfileForm(profile)
  } catch {
    // 使用本地缓存即可
  }
}

async function saveProfile() {
  const name = nickname.value.trim()
  if (!name) {
    ElMessage.warning('请输入昵称')
    return
  }
  if (name.length > 64) {
    ElMessage.warning('昵称不能超过 64 个字符')
    return
  }
  savingProfile.value = true
  try {
    const profile = await updateProfileApi({ nickname: name })
    userStore.setUser(profile)
    ElMessage.success('资料已更新')
    profileVisible.value = false
  } finally {
    savingProfile.value = false
  }
}

function openPassword() {
  resetPasswordForm()
  passwordVisible.value = true
}

function resetPasswordForm() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordFormRef.value?.clearValidate()
}

async function savePassword() {
  const valid = await passwordFormRef.value?.validate().catch(() => false)
  if (!valid || savingPassword.value) return
  savingPassword.value = true
  try {
    await changePasswordApi({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
      confirmPassword: passwordForm.confirmPassword,
    })
    ElMessage.success('密码已修改')
    passwordVisible.value = false
  } finally {
    savingPassword.value = false
  }
}

async function logout() {
  await userStore.logout()
  ElMessage.success('已退出登录')
  await router.replace('/login')
}
</script>

<style scoped lang="scss">
.shell {
  min-height: 100vh;
  background:
    radial-gradient(1200px 420px at 12% -10%, rgba(37, 107, 99, 0.08), transparent 60%),
    radial-gradient(900px 360px at 100% 0%, rgba(63, 127, 120, 0.06), transparent 55%),
    var(--bm-bg);
}

.brand-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  backdrop-filter: blur(12px);
  background: rgba(243, 244, 247, 0.86);
  border-bottom: 1px solid rgba(220, 225, 232, 0.7);
}

.brand-bar__inner {
  max-width: var(--bm-content-max);
  margin: 0 auto;
  padding: 14px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  color: var(--bm-primary);
}

.brand__logo {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: var(--bm-primary-soft);
  border: 1px solid rgba(37, 107, 99, 0.16);
  color: var(--bm-primary);
  box-shadow: var(--bm-shadow);
  flex-shrink: 0;
}

.brand__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.brand__text strong {
  font-size: 1.12rem;
  font-weight: 720;
  color: var(--bm-text);
  letter-spacing: 0.01em;
}

.brand__text span {
  font-size: 0.72rem;
  color: var(--bm-muted);
}

.brand-bar__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.page {
  max-width: var(--bm-content-max);
  margin: 0 auto;
  padding: 16px 24px 40px;
}

.search-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.search-row :deep(.el-button) {
  height: 44px;
  flex-shrink: 0;
}

.content {
  min-height: 40vh;
}

.profile-form .readonly-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.profile-form .readonly-row .el-input {
  flex: 1;
  min-width: 0;
}

.profile-form .field-hint {
  margin: 6px 0 0;
  font-size: 0.75rem;
  color: var(--bm-muted);
  line-height: 1.4;
}

@media (max-width: 720px) {
  .brand-bar__inner,
  .page {
    padding-left: 16px;
    padding-right: 16px;
  }

  .brand-bar__actions {
    gap: 6px;
  }

  .brand-bar__actions .el-button {
    padding: 8px 10px;
  }

  .search-row {
    flex-direction: column;
    align-items: stretch;
  }

  .search-row .el-button {
    width: 100%;
  }
}
</style>
