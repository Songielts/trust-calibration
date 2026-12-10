<template>
  <main class="page login" translate="no">
    <div class="card">
      <div class="eyebrow">Researchers only</div>
      <h1>Dashboard sign-in</h1>
      <p class="muted small">
        Sign in with a researcher account. The admin account is set by <code>ADMIN_USERNAME</code> /
        <code>ADMIN_PASSWORD</code>; a read-only account <code>viewer</code> exists if <code>VIEWER_PASSWORD</code> is set.
      </p>
      <el-input v-model="username" placeholder="Username" size="large" autocomplete="username" />
      <el-input v-model="password" type="password" show-password placeholder="Password" size="large"
                autocomplete="current-password" class="password" @keyup.enter="login" />
      <div class="actions">
        <el-button type="primary" size="large" :loading="loading" :disabled="!username || !password" @click="login">
          Sign in
        </el-button>
      </div>
    </div>
  </main>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminApi } from '../../api'
import { saveAuth } from '../../auth'

const router = useRouter()
const username = ref('admin')
const password = ref('')
const loading = ref(false)

async function login() {
  if (!username.value || !password.value) return
  loading.value = true
  try {
    // The response holds a signed JWT; every dashboard request then sends it as "Authorization: Bearer ..."
    const res = await adminApi.login(username.value.trim(), password.value)
    saveAuth(res)
    router.push('/admin')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login { max-width: 460px; padding-top: 80px; }
.password { margin-top: 12px; }
</style>
