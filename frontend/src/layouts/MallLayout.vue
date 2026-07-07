<template>
  <div>
    <header class="mall-header">
      <div class="header-inner">
        <router-link to="/" class="logo">
          <el-icon size="26"><ShoppingBag /></el-icon>
          <span>{{ $t('app.title') }}</span>
        </router-link>

        <el-input
          v-model="keyword"
          class="search-box"
          :placeholder="$t('nav.searchPlaceholder')"
          clearable
          @keyup.enter="doSearch"
        >
          <template #append>
            <el-button :icon="Search" @click="doSearch" />
          </template>
        </el-input>

        <nav class="header-nav">
          <router-link to="/">
            <el-icon><ChatDotRound /></el-icon>
            {{ $t('nav.assistant') }}
          </router-link>
          <router-link to="/products">{{ $t('nav.products') }}</router-link>
          <router-link to="/cart">
            <el-icon><ShoppingCart /></el-icon>
            {{ $t('nav.cart') }}
          </router-link>
          <router-link v-if="auth.isLoggedIn" to="/orders">{{ $t('nav.myOrders') }}</router-link>

          <template v-if="auth.isLoggedIn">
            <el-dropdown @command="onCommand">
              <span class="user-entry">
                <el-icon><User /></el-icon>
                {{ auth.user?.nickname || auth.user?.username }}
                <el-icon><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">{{ $t('nav.profile') }}</el-dropdown-item>
                  <el-dropdown-item command="addresses">{{ $t('nav.addresses') }}</el-dropdown-item>
                  <el-dropdown-item v-if="auth.isAdmin" command="admin" divided>
                    {{ $t('nav.adminConsole') }}
                  </el-dropdown-item>
                  <el-dropdown-item command="logout" divided>{{ $t('nav.logout') }}</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link to="/login">{{ $t('nav.login') }}</router-link>
            <router-link to="/register">{{ $t('nav.register') }}</router-link>
          </template>

          <LangSwitcher />
        </nav>
      </div>
    </header>

    <main>
      <router-view />
    </main>

    <footer class="mall-footer">{{ $t('app.footer') }}</footer>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import LangSwitcher from '../components/LangSwitcher.vue'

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
