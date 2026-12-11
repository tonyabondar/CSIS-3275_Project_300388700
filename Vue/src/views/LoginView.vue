<script setup>
import { computed, reactive } from 'vue';
import { storeToRefs } from 'pinia';
import { Lock } from 'lucide-vue-next';
import { RouterLink, useRoute, useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import { sanitizeRedirectPath, useAuthStore } from '@/stores/auth';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const { loading, error } = storeToRefs(authStore);

const form = reactive({
  username: '',
  password: '',
});

const returnPath = computed(() => {
  const queryRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : '';
  return sanitizeRedirectPath(queryRedirect || authStore.returnUrl);
});

async function handleSubmit() {
  try {
    await authStore.login({
      username: form.username,
      password: form.password,
    });
    const target = authStore.consumeReturnUrl(
      typeof route.query.redirect === 'string' ? route.query.redirect : undefined,
    );
    router.replace(target);
  } catch {
    // Error is displayed via authStore.error
  }
}
</script>

<template>
  <div class="space-y-6 max-w-md mx-auto">
    <PanelTitleCard
      title="Sign In"
      :subtitle="`Authentication is required to access ${returnPath}.`"
    />

    <form
      class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-5"
      @submit.prevent="handleSubmit"
    >
      <div class="flex items-center gap-2 text-xs font-medium text-slate-600">
        <Lock class="w-4 h-4 text-slate-500 shrink-0" :stroke-width="1.75" />
        <span>Enter your system credentials</span>
      </div>

      <div
        v-if="error"
        class="border border-red-200 bg-red-50 rounded-md px-4 py-3 text-xs text-red-700"
        role="alert"
      >
        {{ error }}
      </div>

      <div>
        <label for="login-username" class="block text-xs font-medium text-slate-700 mb-1.5">
          Username
        </label>
        <input
          id="login-username"
          v-model.trim="form.username"
          type="text"
          autocomplete="username"
          required
          class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
        />
      </div>

      <div>
        <label for="login-password" class="block text-xs font-medium text-slate-700 mb-1.5">
          Password
        </label>
        <input
          id="login-password"
          v-model="form.password"
          type="password"
          autocomplete="current-password"
          required
          class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
        />
      </div>

      <div class="pt-2 flex items-center justify-between gap-3 border-t border-slate-200">
        <RouterLink
          to="/"
          class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 transition-colors duration-150 whitespace-nowrap shrink-0"
        >
          Back to Home
        </RouterLink>
        <button
          type="submit"
          :disabled="loading"
          class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
        >
          {{ loading ? 'Signing in...' : 'Sign In' }}
        </button>
      </div>
    </form>
  </div>
</template>
