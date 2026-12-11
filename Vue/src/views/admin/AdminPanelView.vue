<script setup>
import { computed, onMounted, ref, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { Building2, DoorOpen, RefreshCw, Users } from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import AdminEmergenciesSection from '@/components/admin/AdminEmergenciesSection.vue';
import AdminOfficesSection from '@/components/admin/AdminOfficesSection.vue';
import AdminStaffSection from '@/components/admin/AdminStaffSection.vue';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAdminStore } from '@/stores/admin';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const authStore = useAuthStore();
const adminStore = useAdminStore();

const { username, role, isAuthenticated } = storeToRefs(authStore);
const { emergencies, offices, staff, loading, error, roleError, isSysAdmin } =
  storeToRefs(adminStore);

const activeTab = ref('emergencies');

const availableTabs = computed(() => {
  const tabs = [
    {
      id: 'emergencies',
      label: 'Emergencies',
      count: emergencies.value.length,
      icon: Building2,
    },
    {
      id: 'offices',
      label: 'Offices',
      count: offices.value.length,
      icon: DoorOpen,
    },
  ];
  if (isSysAdmin.value) {
    tabs.push({
      id: 'staff',
      label: 'Staff (SysAdmin)',
      count: staff.value.length,
      icon: Users,
    });
  }
  return tabs;
});

const headerSubtitle = computed(() => {
  const parts = [];
  if (role.value) {
    parts.push(`Role: ${role.value}`);
  }
  if (username.value) {
    parts.push(`User: ${username.value}`);
  }
  return (
    parts.join(' · ') || 'Manage emergency departments, consultation offices, and system staff.'
  );
});

function redirectToLogin() {
  authStore.setReturnUrl('/admin');
  router.replace({
    name: 'login',
    query: { redirect: '/admin' },
  });
}

async function handleReauthenticate() {
  adminStore.resetState();
  await authStore.logout();
  authStore.setReturnUrl('/admin');
  router.push({
    name: 'login',
    query: { redirect: '/admin' },
  });
}

async function loadPanel() {
  if (!isAuthenticated.value) {
    redirectToLogin();
    return;
  }
  const status = await adminStore.loadAllData();
  if (status === 'unauthenticated') {
    redirectToLogin();
  }
}

watch(isSysAdmin, (allowed) => {
  if (!allowed && activeTab.value === 'staff') {
    activeTab.value = 'emergencies';
  }
});

onMounted(() => {
  loadPanel();
});
</script>

<template>
  <div class="space-y-6">
    <StateFeedback
      v-if="loading && !emergencies.length && !offices.length && !roleError && !error"
      state="loading"
      :rows="5"
    />

    <template v-else-if="roleError">
      <PanelTitleCard title="Administration Panel" :subtitle="headerSubtitle" />
      <StateFeedback
        state="error"
        title="Administrator or SysAdmin role required"
        :message="roleError"
        action-label="Sign In Again"
        @action="handleReauthenticate"
      />
    </template>

    <template v-else-if="error">
      <PanelTitleCard title="Administration Panel" :subtitle="headerSubtitle">
        <template #actions>
          <button
            type="button"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleReauthenticate"
          >
            <span>Sign In Again</span>
          </button>
        </template>
      </PanelTitleCard>
      <StateFeedback
        state="error"
        title="Failed to load administration panel"
        :message="error"
        action-label="Retry"
        @action="loadPanel"
      />
    </template>

    <template v-else>
      <PanelTitleCard title="Administration Panel" :subtitle="headerSubtitle">
        <template #actions>
          <button
            type="button"
            :disabled="loading"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="loadPanel"
          >
            <RefreshCw
              class="w-3.5 h-3.5 shrink-0"
              :class="{ 'animate-spin': loading }"
              :stroke-width="1.75"
            />
            <span>Refresh</span>
          </button>
        </template>

        <template #toolbar>
          <div class="flex flex-wrap items-center gap-6" role="tablist" aria-label="Admin sections">
            <button
              v-for="tab in availableTabs"
              :key="tab.id"
              type="button"
              role="tab"
              :aria-selected="activeTab === tab.id"
              class="inline-flex items-center gap-2 py-2 border-b-2 text-sm font-medium transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
              :class="
                activeTab === tab.id
                  ? 'text-slate-900 border-slate-900'
                  : 'text-slate-600 border-transparent hover:text-slate-900 hover:border-slate-300'
              "
              @click="activeTab = tab.id"
            >
              <component :is="tab.icon" class="w-4 h-4 shrink-0" :stroke-width="1.75" />
              <span>{{ tab.label }}</span>
              <span class="font-mono text-xs tabular-nums text-slate-500"> ({{ tab.count }}) </span>
            </button>
          </div>
        </template>
      </PanelTitleCard>

      <AdminEmergenciesSection
        v-if="activeTab === 'emergencies'"
        @unauthenticated="redirectToLogin"
      />
      <AdminOfficesSection v-else-if="activeTab === 'offices'" @unauthenticated="redirectToLogin" />
      <AdminStaffSection
        v-else-if="activeTab === 'staff' && isSysAdmin"
        @unauthenticated="redirectToLogin"
        @refresh="loadPanel"
      />
    </template>
  </div>
</template>
