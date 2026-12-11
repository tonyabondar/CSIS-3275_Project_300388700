<script setup>
import { onMounted } from 'vue';
import { storeToRefs } from 'pinia';
import { RefreshCw } from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import EmergencyListTable from '@/components/EmergencyListTable.vue';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useDashboardStore } from '@/stores/dashboard';

const router = useRouter();
const dashboardStore = useDashboardStore();
const { emergencies, emergenciesLoading, emergenciesError } = storeToRefs(dashboardStore);

function openDepartmentQueue(department) {
  router.push({
    name: 'dashboard-queue',
    params: { emergencyId: department.id },
  });
}

onMounted(() => {
  dashboardStore.loadEmergencies();
});
</script>

<template>
  <div class="space-y-6">
    <PanelTitleCard
      title="Departments"
      subtitle="Select an emergency department to view its live ticket queue."
    >
      <template #actions>
        <button
          type="button"
          :disabled="emergenciesLoading"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="dashboardStore.loadEmergencies()"
        >
          <RefreshCw
            class="w-3.5 h-3.5 shrink-0"
            :class="{ 'animate-spin': emergenciesLoading }"
            :stroke-width="1.75"
          />
          <span>Refresh</span>
        </button>
      </template>
    </PanelTitleCard>

    <StateFeedback v-if="emergenciesLoading && !emergencies.length" state="loading" :rows="5" />

    <StateFeedback
      v-else-if="emergenciesError"
      state="error"
      title="Failed to load departments"
      :message="emergenciesError"
      action-label="Retry"
      @action="dashboardStore.loadEmergencies()"
    />

    <StateFeedback
      v-else-if="!emergencies.length"
      state="empty"
      title="No departments available"
      message="No emergency departments were returned by the server."
      action-label="Refresh"
      @action="dashboardStore.loadEmergencies()"
    />

    <EmergencyListTable v-else :items="emergencies" @select="openDepartmentQueue" />
  </div>
</template>
