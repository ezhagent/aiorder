<template>
  <el-container class="admin-shell">
    <el-aside width="210px" class="admin-aside">
      <div class="admin-logo">
        <el-icon size="22"><ShoppingBag /></el-icon>
        <span>{{ $t('admin.logo') }}</span>
      </div>
      <el-menu router :default-active="$route.path" class="admin-menu">
        <el-menu-item index="/admin/dashboard">
          <el-icon><DataLine /></el-icon>
          <span>{{ $t('admin.menu.dashboard') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/categories">
          <el-icon><Menu /></el-icon>
          <span>{{ $t('admin.menu.categories') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/products">
          <el-icon><Goods /></el-icon>
          <span>{{ $t('admin.menu.products') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <el-icon><List /></el-icon>
          <span>{{ $t('admin.menu.orders') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/users">
          <el-icon><User /></el-icon>
          <span>{{ $t('admin.menu.users') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/reviews">
          <el-icon><ChatDotRound /></el-icon>
          <span>{{ $t('admin.menu.reviews') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/agent">
          <el-icon><Setting /></el-icon>
          <span>{{ $t('admin.menu.agent') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/agent/traces">
          <el-icon><View /></el-icon>
          <span>{{ $t('admin.menu.agentTraces') }}</span>
        </el-menu-item>
        <el-menu-item index="/admin/agent/audit">
          <el-icon><Aim /></el-icon>
          <span>{{ $t('admin.menu.agentAudit') }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="admin-header">
        <router-link to="/" class="back-link">
          <el-icon><Back /></el-icon>
          {{ $t('admin.backToMall') }}
        </router-link>
        <div class="header-right">
          <LangSwitcher />
          <el-dropdown @command="onCommand">
            <span class="user-entry">
              <el-icon><User /></el-icon>
              {{ auth.user?.nickname || auth.user?.username }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">{{ $t('nav.logout') }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import LangSwitcher from '../components/LangSwitcher.vue'

const router = useRouter()
const auth = useAuthStore()

async function onCommand(command) {
  if (command === 'logout') {
    await auth.logout()
    router.push('/login')
  }
}
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
}
.admin-aside {
  background: #fff;
  border-right: 1px solid #e4e7ed;
}
.admin-logo {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 700;
  font-size: 17px;
  color: #409eff;
  padding: 18px 20px;
}
.admin-menu {
  border-right: none;
}
.admin-header {
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.header-right {
  display: flex;
  align-items: center;
  gap: 20px;
}
.back-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #606266;
}
.back-link:hover {
  color: #409eff;
}
.user-entry {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  outline: none;
}
</style>
