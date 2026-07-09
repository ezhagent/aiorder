import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  { path: '/register', component: () => import('../views/Register.vue') },
  {
    path: '/',
    component: () => import('../layouts/MallLayout.vue'),
    children: [
      // AI-first entry point; classic browsing stays at /browse and /products
      { path: '', component: () => import('../views/AiHome.vue') },
      { path: 'browse', component: () => import('../views/Home.vue') },
      { path: 'products', component: () => import('../views/ProductList.vue') },
      { path: 'products/:id', component: () => import('../views/ProductDetail.vue') },
      { path: 'cart', component: () => import('../views/Cart.vue'), meta: { requiresAuth: true } },
      { path: 'checkout', component: () => import('../views/Checkout.vue'), meta: { requiresAuth: true } },
      { path: 'orders', component: () => import('../views/Orders.vue'), meta: { requiresAuth: true } },
      { path: 'orders/:id', component: () => import('../views/OrderDetail.vue'), meta: { requiresAuth: true } },
      { path: 'addresses', component: () => import('../views/Address.vue'), meta: { requiresAuth: true } },
      { path: 'profile', component: () => import('../views/Profile.vue'), meta: { requiresAuth: true } }
    ]
  },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', component: () => import('../views/admin/Dashboard.vue') },
      { path: 'categories', component: () => import('../views/admin/Categories.vue') },
      { path: 'products', component: () => import('../views/admin/Products.vue') },
      { path: 'orders', component: () => import('../views/admin/OrdersAdmin.vue') },
      { path: 'users', component: () => import('../views/admin/Users.vue') },
      { path: 'reviews', component: () => import('../views/admin/Reviews.vue') },
      { path: 'agent', component: () => import('../views/admin/AgentSettings.vue') },
      { path: 'agent/traces', component: () => import('../views/admin/AgentTraces.vue') },
      { path: 'agent/audit', component: () => import('../views/admin/AgentAudit.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// frontend guards improve UX only; the backend enforces real authorization
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return { path: '/' }
  }
  return true
})

export default router
