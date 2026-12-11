import './assets/main.css';

import { createPinia } from 'pinia';
import { createApp } from 'vue';
import { setApiAuthHandlers } from '@/services/api';
import { useAuthStore } from '@/stores/auth';
import App from './App.vue';
import router from './router';

const app = createApp(App);
const pinia = createPinia();

app.use(pinia);
app.use(router);

const authStore = useAuthStore(pinia);

setApiAuthHandlers({
  onUnauthorized: () => {
    authStore.clearAuth();
    const currentRoute = router.currentRoute.value;
    if (currentRoute.name !== 'login') {
      const returnPath = currentRoute.fullPath || '/';
      authStore.setReturnUrl(returnPath);
      router.push({
        name: 'login',
        query: { redirect: returnPath },
      });
    }
  },
});

app.mount('#app');
