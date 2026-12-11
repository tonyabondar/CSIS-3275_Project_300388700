<script setup>
import { ref } from 'vue';
import { storeToRefs } from 'pinia';
import { LogIn, LogOut } from 'lucide-vue-next';
import { RouterLink, useRoute, useRouter } from 'vue-router';
import { useAdminStore } from '@/stores/admin';
import { useAuthStore } from '@/stores/auth';
import { useDoctorStore } from '@/stores/doctor';
import { usePanelsStore } from '@/stores/panels';

const route = useRoute();
const router = useRouter();
const adminStore = useAdminStore();
const authStore = useAuthStore();
const doctorStore = useDoctorStore();
const panelsStore = usePanelsStore();

const { isAuthenticated } = storeToRefs(authStore);
const { isHome, panelsList, systemTitle } = storeToRefs(panelsStore);
const loggingOut = ref(false);

function handlePrimaryAction() {
  if (isHome.value) {
    router.push('/visitor');
  } else {
    router.push('/');
  }
}

async function handleAuthAction() {
  if (isAuthenticated.value) {
    loggingOut.value = true;
    try {
      await authStore.logout();
      adminStore.resetState();
      doctorStore.resetState();
      if (
        route.path.startsWith('/doctor') ||
        route.path.startsWith('/triage') ||
        route.path.startsWith('/admin')
      ) {
        await router.replace('/');
      }
    } finally {
      loggingOut.value = false;
    }
    return;
  }

  if (route.path !== '/login') {
    authStore.setReturnUrl(route.fullPath);
    router.push({
      name: 'login',
      query: { redirect: route.fullPath },
    });
  }
}
</script>

<template>
  <header class="bg-white border-b border-slate-200">
    <div class="max-w-[1200px] mx-auto px-6 h-16 flex items-center justify-between gap-8">
      <RouterLink
        to="/"
        class="font-display text-base font-semibold tracking-tight text-slate-900 whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
      >
        {{ systemTitle }}
      </RouterLink>

      <nav aria-label="Panel navigation" class="hidden md:flex items-center gap-6">
        <RouterLink
          v-for="panel in panelsList"
          :key="panel.id"
          :to="panel.path"
          class="text-sm font-medium whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors duration-150 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
          :class="
            route.meta.panel === panel.id
              ? 'text-slate-900 border-slate-900'
              : 'text-slate-600 border-transparent hover:text-slate-900 hover:border-slate-300'
          "
        >
          {{ panel.navLabel }}
        </RouterLink>
      </nav>

      <div class="flex items-center gap-2 shrink-0">
        <button
          type="button"
          class="px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          :class="
            isHome
              ? 'bg-slate-900 text-white border-slate-900 hover:bg-slate-800'
              : 'bg-white text-slate-900 border-slate-300 hover:bg-slate-100 hover:border-slate-400'
          "
          @click="handlePrimaryAction"
        >
          {{ isHome ? 'Enter Ticket Number' : 'Back to Home' }}
        </button>

        <button
          type="button"
          :disabled="loggingOut"
          class="inline-flex items-center gap-1.5 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleAuthAction"
        >
          <LogOut v-if="isAuthenticated" class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <LogIn v-else class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <span>{{ isAuthenticated ? (loggingOut ? 'Logging out...' : 'Logout') : 'Login' }}</span>
        </button>
      </div>
    </div>
  </header>
</template>
