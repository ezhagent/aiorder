<template>
  <div>
    <header class="mall-header">
      <div class="header-inner">
        <router-link to="/" class="logo">
          <el-icon size="26"><ShoppingBag /></el-icon>
          <span>Web Order Mall</span>
        </router-link>

        <el-input
          v-model="keyword"
          class="search-box"
          placeholder="Search products..."
          clearable
          @keyup.enter="doSearch"
        >
          <template #append>
            <el-button :icon="Search" @click="doSearch" />
          </template>
        </el-input>

        <nav class="header-nav">
          <router-link to="/products">Products</router-link>
          <router-link to="/cart">
            <el-icon><ShoppingCart /></el-icon>
            Cart
          </router-link>
          <router-link v-if="auth.isLoggedIn" to="/orders">My Orders</router-link>

          <template v-if="auth.isLoggedIn">
            <el-dropdown @command="onCommand">
              <span class="user-entry">
                <el-icon><User /></el-icon>
                {{ auth.user?.nickname || auth.user?.username }}
                <el-icon><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">Profile</el-dropdown-item>
                  <el-dropdown-item command="addresses">Addresses</el-dropdown-item>
                  <el-dropdown-item v-if="auth.isAdmin" command="admin" divided>Admin console</el-dropdown-item>
                  <el-dropdown-item command="logout" divided>Log out</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link to="/login">Log in</router-link>
            <router-link to="/register">Register</router-link>
          </template>
        </nav>
      </div>
    </header>

    <main>
      <router-view />
    </main>

    <footer class="mall-footer">Web Order Mall — course project demo</footer>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const keyword = ref('')

function doSearch() {
  router.push({ path: '/products', query: keyword.value ? { keyword: keyword.value } : {} })
}

async function onCommand(command) {
  if (command === 'logout') {
    await auth.logout()
    router.push('/login')
  } else if (command === 'admin') {
    router.push('/admin')
  } else {
    router.push('/' + command)
  }
}
</script>

<style scoped>
.mall-header {
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  position: sticky;
  top: 0;
  z-index: 100;
}
.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 12px 16px;
  display: flex;
  align-items: center;
  gap: 24px;
}
.logo {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 20px;
  font-weight: 700;
  color: #409eff;
  white-space: nowrap;
}
.search-box {
  max-width: 420px;
  flex: 1;
}
.header-nav {
  display: flex;
  align-items: center;
  gap: 18px;
  white-space: nowrap;
}
.header-nav a {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #303133;
}
.header-nav a:hover {
  color: #409eff;
}
.user-entry {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: #303133;
  outline: none;
}
.mall-footer {
  text-align: center;
  color: #909399;
  padding: 24px 0;
  font-size: 13px;
}
</style>
