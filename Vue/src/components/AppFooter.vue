<script setup>
import { storeToRefs } from 'pinia';
import { RouterLink, useRouter } from 'vue-router';
import { useAuthStore } from '@/stores/auth';
import { usePanelsStore } from '@/stores/panels';

const router = useRouter();
const authStore = useAuthStore();
const panelsStore = usePanelsStore();
const { isAuthenticated, username } = storeToRefs(authStore);
const { panelsList, systemTitle } = storeToRefs(panelsStore);

async function handleSignOut() {
  await authStore.logout();
  router.push('/');
}
</script>

<template>
  <footer class="bg-white border-t border-slate-200">
    <div
      class="max-w-[1200px] mx-auto px-6 py-5 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 text-xs text-slate-500"
    >
      <span>{{ systemTitle }}</span>
      <div class="flex flex-wrap items-center gap-6">
        <RouterLink
          v-for="panel in panelsList"
          :key="panel.id"
          :to="panel.path"
          class="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0"
        >
          {{ panel.navLabel }}
        </RouterLink>
        <button
          v-if="isAuthenticated"
          type="button"
          class="text-slate-600 hover:text-slate-900 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          @click="handleSignOut"
        >
          Sign Out<template v-if="username"> ({{ username }})</template>
        </button>
      </div>
    </div>
  </footer>
</template>
