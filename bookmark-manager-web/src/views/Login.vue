<template>
  <div class="auth-page">
    <div class="auth-panel">
      <div class="auth-brand">
        <div class="mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none">
            <path
              d="M5 4.5h14a1.5 1.5 0 0 1 1.5 1.5v13.2c0 1-.9 1.6-1.7 1.1L12 15.8 5.2 20.3c-.8.5-1.7-.1-1.7-1.1V6A1.5 1.5 0 0 1 5 4.5z"
              fill="currentColor"
            />
          </svg>
        </div>
        <div>
          <h1>网址收藏</h1>
          <p>登录后管理你的个人网址导航</p>
        </div>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" />
        </el-form-item>
        <el-button type="primary" class="submit" :loading="loading" @click="submit">登录</el-button>
      </el-form>

      <p class="switch">
        还没有账号？
        <router-link to="/register">立即注册</router-link>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const router = useRouter()
const route = useRoute()
const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({
  email: '',
  password: '',
})

const rules: FormRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
  ],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await userStore.login(form.email.trim(), form.password)
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.auth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  background:
    radial-gradient(circle at 12% 18%, rgba(37, 107, 99, 0.12), transparent 34%),
    linear-gradient(180deg, #eef1f5 0%, var(--bm-bg) 100%);
}

.auth-panel {
  width: min(420px, 100%);
  background: var(--bm-surface);
  border: 1px solid var(--bm-border);
  border-radius: 20px;
  padding: 32px;
  box-shadow: var(--bm-shadow);
}

.auth-brand {
  display: flex;
  gap: 14px;
  align-items: center;
  margin-bottom: 28px;
}

.mark {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  background: linear-gradient(145deg, #3a8a80, var(--bm-primary));
  color: #fff;
}

h1 {
  margin: 0;
  font-size: 1.4rem;
}

.auth-brand p,
.switch {
  color: var(--bm-muted);
}

.auth-brand p {
  margin: 4px 0 0;
  font-size: 0.9rem;
}

.submit {
  width: 100%;
  min-height: 42px;
  margin-top: 8px;
}

.switch {
  margin: 18px 0 0;
  text-align: center;
}

.switch a {
  color: var(--bm-primary);
  font-weight: 600;
}
</style>
