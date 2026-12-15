import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

declare module 'vue-router' {
  interface RouteMeta {
    /** 需要登录 */
    requiresAuth?: boolean
    /** 需要管理员角色 */
    requiresAdmin?: boolean
    /** 仅未登录可访问，已登录则跳首页 */
    guestOnly?: boolean
  }
}

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { guestOnly: true },
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/Register.vue'),
    meta: { guestOnly: true },
  },
  {
    path: '/',
    component: () => import('@/layouts/BasicLayout.vue'),
    children: [
      { path: '', name: 'Home', component: () => import('@/views/Home.vue') },
      {
        path: 'products',
        name: 'ProductList',
        component: () => import('@/views/ProductList.vue'),
      },
      // 静态段路由放在 :id 之前便于阅读。
      // Vue Router 4 按路径打分匹配，静态段优先级本就高于动态参数，
      // 因此 /products/publish 不会被 /products/:id 吞掉。
      {
        path: 'products/publish',
        name: 'ProductPublish',
        component: () => import('@/views/ProductPublish.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'products/edit/:id',
        name: 'ProductEdit',
        component: () => import('@/views/ProductEdit.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'products/:id',
        name: 'ProductDetail',
        component: () => import('@/views/ProductDetail.vue'),
      },
      {
        path: 'my-products',
        name: 'MyProducts',
        component: () => import('@/views/MyProducts.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'favorites',
        name: 'Favorites',
        component: () => import('@/views/Favorites.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'trades',
        name: 'TradeList',
        component: () => import('@/views/TradeList.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'trades/:id',
        name: 'TradeDetail',
        component: () => import('@/views/TradeDetail.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'appointments',
        name: 'Appointments',
        component: () => import('@/views/Appointments.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'ratings',
        name: 'MyRatings',
        component: () => import('@/views/MyRatings.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/Profile.vue'),
        meta: { requiresAuth: true },
      },
      {
        path: 'users/:id',
        name: 'SellerProfile',
        component: () => import('@/views/SellerProfile.vue'),
      },
    ],
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    // meta 会被子路由继承：Vue Router 4 的 to.meta 是所有匹配记录的合并结果
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      {
        path: '',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
      },
      {
        path: 'products',
        name: 'AdminProducts',
        component: () => import('@/views/admin/Products.vue'),
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/Users.vue'),
      },
      {
        path: 'categories',
        name: 'AdminCategories',
        component: () => import('@/views/admin/Categories.vue'),
      },
      {
        path: 'locations',
        name: 'AdminLocations',
        component: () => import('@/views/admin/Locations.vue'),
      },
      {
        path: 'trades',
        name: 'AdminTrades',
        component: () => import('@/views/admin/Trades.vue'),
      },
      {
        path: 'reports',
        name: 'AdminReports',
        component: () => import('@/views/admin/Reports.vue'),
      },
      {
        path: 'ratings',
        name: 'AdminRatings',
        component: () => import('@/views/admin/Ratings.vue'),
      },
    ],
  },
  // 兜底：未匹配的路径回首页，避免渲染空白页
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()
  const loggedIn = userStore.isLoggedIn()

  if (to.meta.guestOnly && loggedIn) {
    return { name: 'Home' }
  }

  if (!to.meta.requiresAuth) {
    return true
  }

  if (!loggedIn) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }

  if (to.meta.requiresAdmin) {
    // 刷新页面后 token 仍在但 userInfo 已丢失，此时 isAdmin() 会返回 false，
    // 把真正的管理员挡在后台之外。所以判定角色前必须先补拉一次用户信息。
    if (userStore.userInfo === null) {
      try {
        await userStore.fetchUserInfo()
      } catch {
        return { name: 'Login' }
      }
    }
    if (!userStore.isAdmin()) {
      return { name: 'Home' }
    }
  }

  return true
})

export default router
